package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 동시 확정 검증. <b>조건부 UPDATE 가 외부 호출을 하나로 좁히는지</b>를 본다.
 *
 * <p>상태를 안 바꾸는 조건으로는 배타가 안 된다 — 같은 행을 두 요청이 순차로 잠그고
 * 조건을 다시 평가하면 둘 다 통과한다. {@code REQUESTED → CONFIRMING} 전이 자체가 락이다.
 *
 * <p>실패한 요청의 <b>예외 코드까지 수집해 단정</b>한다. 성공 건수만 보면 나머지가
 * 다른 이유로(예: NPE) 실패해도 통과해버린다.
 */
@SpringBootTest
// 대사 배치가 테스트 중에 돌면 CONFIRMING 행을 만료시켜 비결정적이 된다
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("충전 확정 동시성")
class ChargeConfirmConcurrencyTest {

    private static final int AMOUNT = 10_000;
    private static final int THREADS = 10;

    @Autowired ChargeService chargeService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private String orderId;
    private String paymentKey;
    private int balanceBefore;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        paymentKey = "test_key_" + UUID.randomUUID();
        orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
        balanceBefore = balance();

        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(
                new TossPaymentResponse(paymentKey, orderId, "DONE", AMOUNT, AMOUNT, "KRW",
                        OffsetDateTime.parse("2026-12-11T01:00:00+09:00"), "카드", null, "{}"));
    }

    @Test
    @DisplayName("동시에 확정해도 한 번만 반영되고 토스도 한 번만 부른다")
    void 동시_확정() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        CountDownLatch ready = new CountDownLatch(THREADS);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(THREADS);
        AtomicInteger success = new AtomicInteger();
        var failures = new ConcurrentLinkedQueue<String>();

        for (int i = 0; i < THREADS; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    chargeService.confirm(userId, orderId, new ChargeConfirmRequest(paymentKey, AMOUNT));
                    success.incrementAndGet();
                } catch (GeneralException e) {
                    failures.add(e.getCode().getCode());
                } catch (Exception e) {
                    failures.add(e.getClass().getSimpleName());   // 예상 밖 실패를 드러낸다
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        done.await(60, TimeUnit.SECONDS);
        pool.shutdownNow();

        // 성공 1건, 토스 호출 1회 — 조건부 UPDATE 가 외부 호출을 좁혔다
        assertThat(success.get()).isEqualTo(1);
        verify(tossClient, times(1)).confirm(anyString(), anyString(), anyInt());

        // 나머지 9건이 "정상 거절" 인지 확인한다. 다른 이유로 실패했다면 여기서 드러난다
        assertThat(failures).hasSize(THREADS - 1);
        assertThat(List.copyOf(failures))
                .containsOnly(ChargeErrorCode._NOT_CONFIRMABLE.getCode());

        // 돈은 한 번만 늘었고 원장도 한 줄이다
        assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(balance()).isEqualTo(ledgerSum());
        assertThat(chargeLedgerCount()).isEqualTo(1);
        assertThat(txStatus()).isEqualTo("APPROVED");
    }

    private int balance() {
        Integer b = jdbc.queryForObject(
                "SELECT COALESCE((SELECT balance FROM wallet WHERE user_id = ?), 0)", Integer.class, userId);
        return b == null ? 0 : b;
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private int chargeLedgerCount() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM wallet_ledger l
                  JOIN wallet_charge c ON c.id = l.ref_id
                  JOIN pg_transaction t ON t.id = c.pg_transaction_id
                 WHERE l.ref_type = 'WALLET_CHARGE' AND l.type = 'CHARGE' AND t.pg_order_id = ?""",
                Integer.class, orderId);
    }

    private String txStatus() {
        return jdbc.queryForObject("SELECT status FROM pg_transaction WHERE pg_order_id = ?",
                String.class, orderId);
    }
}
