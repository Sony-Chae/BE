package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 웹훅 수신 검증. 노리는 것은 <b>{@code CONFIRMING} 으로 남은 거래를 확정하는 것</b>이다 —
 * 우리가 승인 요청을 보냈지만 결과를 못 들은 건.
 *
 * <p>가장 중요한 단정은 <b>위조 웹훅이 잔액을 늘리지 못한다</b>는 것이다.
 * 인증 없는 공개 엔드포인트라 누구나 보낼 수 있고, 본문을 믿으면 무료 충전이 된다.
 */
@SpringBootTest
// 대사 배치가 테스트 중에 돌면 CONFIRMING 행을 만료시켜 비결정적이 된다
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("토스 웹훅")
class TossWebhookTest {

    private static final int AMOUNT = 10_000;

    @Autowired TossWebhookService webhookService;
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
    }

    /** 승인 요청을 보냈지만 결과를 못 들은 상태를 만든다 (CONFIRMING + paymentKey 저장) */
    private void givenConfirmTimedOut() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new com.sonchae.payment.toss.TossApiException(null, null));
        try {
            chargeService.confirm(userId, orderId, new ChargeConfirmRequest(paymentKey, AMOUNT));
        } catch (RuntimeException ignored) {
            // 503 이 나는 것이 정상이다
        }
        assertThat(txStatus()).isEqualTo("CONFIRMING");
    }

    private TossPaymentResponse done(String forOrderId, int amount) {
        return new TossPaymentResponse(paymentKey, forOrderId, "DONE", amount, amount, "KRW",
                OffsetDateTime.parse("2026-12-11T10:00:00+09:00"), "카드", null, "{}");
    }

    private String webhook(String forOrderId, String status) {
        return """
                {"eventType":"PAYMENT_STATUS_CHANGED","createdAt":"2026-12-11T10:00:00.000000",
                 "data":{"paymentKey":"%s","orderId":"%s","status":"%s","totalAmount":%d,
                         "balanceAmount":%d,"currency":"KRW","mId":"tosspayments"}}"""
                .formatted(paymentKey, forOrderId, status, AMOUNT, AMOUNT);
    }

    // ---------- 핵심: 놓친 승인을 복구한다 ----------

    @Test
    @DisplayName("CONFIRMING 으로 남은 거래를 웹훅으로 확정한다 — 이게 웹훅의 존재 이유다")
    void 놓친_승인_복구() {
        givenConfirmTimedOut();
        given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(done(orderId, AMOUNT)));

        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(result()).isEqualTo("APPLIED");
        assertThat(txStatus()).isEqualTo("APPROVED");
        assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(balance()).isEqualTo(ledgerSum());
        assertThat(chargeLedgerCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 웹훅이 세 번 와도 원장은 한 줄 — 토스는 최대 7회 재전송한다")
    void 중복_수신() {
        givenConfirmTimedOut();
        given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(done(orderId, AMOUNT)));

        webhookService.receive(webhook(orderId, "DONE"));
        webhookService.receive(webhook(orderId, "DONE"));
        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(chargeLedgerCount()).isEqualTo(1);
        assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(balance()).isEqualTo(ledgerSum());
        assertThat(result()).isEqualTo("DUPLICATE");      // 마지막 수신 결과
        assertThat(logCount()).isEqualTo(3);              // 원문은 세 건 다 남는다
    }

    // ---------- 핵심: 위조가 막힌다 ----------

    @Test
    @DisplayName("본문이 DONE 이라고 해도 토스 조회가 DONE 이 아니면 반영하지 않는다")
    void 위조된_상태() {
        givenConfirmTimedOut();
        // 공격자는 본문에 DONE 을 쓰지만, 실제 토스 상태는 승인 전이다
        given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(
                new TossPaymentResponse(paymentKey, orderId, "IN_PROGRESS", AMOUNT, AMOUNT,
                        "KRW", null, "카드", null, "{}")));

        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(result()).isEqualTo("SKIPPED");
        assertThat(balance()).isEqualTo(balanceBefore);
        assertThat(chargeLedgerCount()).isZero();
    }

    @Test
    @DisplayName("남의 결제키로 우리 주문번호를 반영시킬 수 없다 — 조회 결과의 orderId 를 대조한다")
    void 결제키_바꿔치기() {
        givenConfirmTimedOut();
        // 조회는 성공하지만 그것은 다른 주문의 결제다
        given(tossClient.findByPaymentKey(paymentKey))
                .willReturn(Optional.of(done("남의-주문번호-0001", AMOUNT)));

        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(result()).isEqualTo("UNMATCHED");
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    @Test
    @DisplayName("금액이 다르면 반영하지 않는다")
    void 금액_불일치() {
        givenConfirmTimedOut();
        given(tossClient.findByPaymentKey(paymentKey))
                .willReturn(Optional.of(done(orderId, AMOUNT * 10)));

        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(result()).isEqualTo("UNMATCHED");
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    @Test
    @DisplayName("승인 요청 전인 거래는 웹훅만으로 반영하지 않는다 — 조회 수단이 우리 것이 아니다")
    void 승인_요청_전() {
        // confirm 을 호출하지 않았으므로 pg_payment_key 가 없다
        webhookService.receive(webhook(orderId, "DONE"));

        assertThat(result()).isEqualTo("SKIPPED");
        assertThat(txStatus()).isEqualTo("REQUESTED");
        assertThat(balance()).isEqualTo(balanceBefore);
        verify(tossClient, never()).findByPaymentKey(anyString());   // 조회조차 하지 않는다
    }

    // ---------- 수신 자체는 실패하지 않는다 ----------

    @Test
    @DisplayName("모르는 거래의 웹훅도 수신은 성공한다 — 원문은 남는다")
    void 모르는_거래() {
        webhookService.receive(webhook(UUID.randomUUID().toString(), "DONE"));

        assertThat(lastResult()).isEqualTo("UNMATCHED");
    }

    @Test
    @DisplayName("본문이 JSON 이 아니어도 예외가 밖으로 나가지 않는다")
    void 깨진_본문() {
        webhookService.receive("not a json at all");

        // 기록은 raw_body 가 JSON 컬럼이라 실패한다. 예외를 삼키고 로그만 남긴다
        assertThat(true).isTrue();
    }

    @Test
    @DisplayName("다루지 않는 이벤트는 SKIPPED — 오류가 아니다")
    void 다른_이벤트() {
        webhookService.receive("""
                {"eventType":"DEPOSIT_CALLBACK","createdAt":"2026-12-11T10:00:00.000000",
                 "data":{"orderId":"%s","status":"WAITING_FOR_DEPOSIT"}}""".formatted(orderId));

        assertThat(lastResult()).isEqualTo("SKIPPED");
    }

    // ---------- 조회 도우미 ----------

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

    /** 이 주문번호로 받은 마지막 웹훅의 처리 결과 */
    private String result() {
        return jdbc.queryForObject(
                "SELECT process_result FROM pg_webhook_log WHERE pg_order_id = ? ORDER BY id DESC LIMIT 1",
                String.class, orderId);
    }

    private String lastResult() {
        return jdbc.queryForObject(
                "SELECT process_result FROM pg_webhook_log ORDER BY id DESC LIMIT 1", String.class);
    }

    private int logCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM pg_webhook_log WHERE pg_order_id = ?",
                Integer.class, orderId);
    }
}
