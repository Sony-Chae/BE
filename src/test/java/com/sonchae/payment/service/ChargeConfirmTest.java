package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeConfirmResponse;
import com.sonchae.payment.exception.ChargeDeclinedException;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossError;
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
 * 충전 확정의 분기 검증. <b>토스 경계만 모킹</b>하고 우리 DB 는 실제로 쓴다 —
 * 조건부 UPDATE 와 유니크 제약은 DB 동작이라 모킹하면 검증할 수 없다.
 *
 * <p>여기서 보는 핵심은 "성공/실패" 가 아니라 <b>결과를 모르는 실패를 FAILED 로 적지 않는가</b> 다.
 * 적어버리면 대사 대상에서 빠져 토스가 승인한 돈이 영구히 사라진다.
 *
 * <p>테이블을 지우지 않고 증감으로 판정한다.
 */
@SpringBootTest
// 대사 배치가 테스트 중에 돌면 CONFIRMING 행을 만료시켜 비결정적이 된다
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("충전 확정")
class ChargeConfirmTest {

    private static final int AMOUNT = 10_000;

    @Autowired ChargeService chargeService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private Long otherUserId;
    private String orderId;
    private int balanceBefore;

    /**
     * 테스트마다 다른 값을 쓴다. {@code uk_pg_tx_payment_key} 가 "같은 결제키로 두 번 처리 못 하게"
     * 막으므로 상수를 쓰면 두 번째 테스트에서 제약에 걸린다 — 실제로도 결제창 인증마다 새 키가 발급된다.
     */
    private String paymentKey;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        otherUserId = jdbc.queryForObject("SELECT id FROM users ORDER BY id DESC LIMIT 1", Long.class);
        paymentKey = "test_key_" + UUID.randomUUID();
        orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
        balanceBefore = balance();
    }

    private ChargeConfirmResponse confirm() {
        return chargeService.confirm(userId, orderId, new ChargeConfirmRequest(paymentKey, AMOUNT));
    }

    private TossPaymentResponse donePayment() {
        return new TossPaymentResponse(paymentKey, orderId, "DONE", AMOUNT, AMOUNT, "KRW",
                OffsetDateTime.parse("2026-12-11T01:00:00+09:00"), "카드", null, "{\"status\":\"DONE\"}");
    }

    // ---------- 토스를 부르기 전에 끝나는 분기 ----------

    @Test
    @DisplayName("남의 충전은 404 — 403 이면 그 거래가 존재한다는 사실이 새어나간다")
    void 남의_충전() {
        assumeTrue(!userId.equals(otherUserId), "사용자가 2명 이상이어야 한다");

        assertThatThrownBy(() -> chargeService.confirm(otherUserId, orderId,
                new ChargeConfirmRequest(paymentKey, AMOUNT)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_FOUND);

        verify(tossClient, never()).confirm(anyString(), anyString(), anyInt());
    }

    @Test
    @DisplayName("없는 주문번호는 404")
    void 없는_주문번호() {
        assertThatThrownBy(() -> chargeService.confirm(userId, UUID.randomUUID().toString(),
                new ChargeConfirmRequest(paymentKey, AMOUNT)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_FOUND);
    }

    @Test
    @DisplayName("금액이 위조되면 토스를 부르지 않는다 — 외부 호출 전에 막는다")
    void 금액_위조() {
        assertThatThrownBy(() -> chargeService.confirm(userId, orderId,
                new ChargeConfirmRequest(paymentKey, AMOUNT * 10)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._AMOUNT_MISMATCH);

        verify(tossClient, never()).confirm(anyString(), anyString(), anyInt());
        assertThat(txStatus()).isEqualTo("REQUESTED");       // 맡지도 않았다
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    // ---------- 승인 성공 ----------

    @Test
    @DisplayName("승인되면 잔액이 늘고 CHARGE 원장이 한 줄 남는다")
    void 승인_성공() {
        given(tossClient.confirm(paymentKey, orderId, AMOUNT)).willReturn(donePayment());

        ChargeConfirmResponse response = confirm();

        assertThat(response.balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(balance()).isEqualTo(ledgerSum());                 // 잔액은 원장의 스냅샷이다
        assertThat(chargeLedgerCount()).isEqualTo(1);
        assertThat(txStatus()).isEqualTo("APPROVED");
        assertThat(chargeStatus()).isEqualTo("DONE");
        // 토스가 말한 것을 원문까지 적는다
        assertThat(jdbc.queryForObject(
                "SELECT pg_status FROM pg_transaction WHERE pg_order_id = ?", String.class, orderId))
                .isEqualTo("DONE");
        assertThat(jdbc.queryForObject(
                "SELECT raw_response IS NOT NULL FROM pg_transaction WHERE pg_order_id = ?",
                Boolean.class, orderId)).isTrue();
    }

    @Test
    @DisplayName("서버가 저장한 금액을 토스에 보낸다 — 클라이언트가 보낸 값을 넘기지 않는다")
    void 저장된_금액을_보낸다() {
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(donePayment());

        confirm();

        verify(tossClient).confirm(paymentKey, orderId, AMOUNT);
    }

    @Test
    @DisplayName("이미 반영된 충전을 다시 확정하면 200 — 원장은 그대로 한 줄이다")
    void 멱등_재확정() {
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(donePayment());
        confirm();

        ChargeConfirmResponse again = confirm();

        assertThat(again.balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(chargeLedgerCount()).isEqualTo(1);
        assertThat(balance()).isEqualTo(ledgerSum());
        verify(tossClient).confirm(anyString(), anyString(), anyInt());   // 두 번째는 토스를 안 부른다
    }

    @Test
    @DisplayName("토스가 '이미 처리된 결제' 라고 하면 조회해서 반영한다 — 실패로 묶으면 돈만 받는다")
    void 이미_처리된_결제() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(
                        new TossError("ALREADY_PROCESSED_PAYMENT", "이미 처리된 결제 입니다."), 400));
        given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(donePayment()));

        ChargeConfirmResponse response = confirm();

        assertThat(response.balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(chargeLedgerCount()).isEqualTo(1);
        assertThat(txStatus()).isEqualTo("APPROVED");
    }

    // ---------- 결과를 모르는 실패: FAILED 로 적지 않는다 ----------

    @Test
    @DisplayName("5xx 는 FAILED 로 적지 않는다 — 적으면 대사에서 빠져 돈이 사라진다")
    void 토스_내부오류() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(new TossError("COMMON_ERROR", "일시적인 오류"), 500));

        assertThatThrownBy(this::confirm)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(PaymentErrorCode._PG_UNAVAILABLE);

        assertThat(txStatus()).isEqualTo("CONFIRMING");      // 대사가 조회할 대상으로 남는다
        assertThat(paymentKeyStored()).isEqualTo(paymentKey);   // 조회 수단이 저장돼 있다
        assertThat(balance()).isEqualTo(balanceBefore);
        assertThat(chargeLedgerCount()).isZero();
    }

    @Test
    @DisplayName("통신 실패도 FAILED 로 적지 않는다")
    void 통신_실패() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(null, null));

        assertThatThrownBy(this::confirm).isInstanceOf(GeneralException.class);

        assertThat(txStatus()).isEqualTo("CONFIRMING");
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    @Test
    @DisplayName("401 은 우리 설정 오류다 — 거래를 실패로 확정하지 않는다")
    void 인증_실패() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(
                        new TossError("UNAUTHORIZED_KEY", "인증되지 않은 시크릿 키"), 401));

        assertThatThrownBy(this::confirm).isInstanceOf(GeneralException.class);

        assertThat(txStatus()).isEqualTo("CONFIRMING");
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    @Test
    @DisplayName("200 인데 DONE 이 아니면 아직 승인 전이다 — 반영하지 않는다")
    void 승인_전_상태() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willReturn(new TossPaymentResponse(paymentKey, orderId, "IN_PROGRESS",
                        AMOUNT, AMOUNT, "KRW", null, "카드", null, "{}"));

        assertThatThrownBy(this::confirm).isInstanceOf(GeneralException.class);

        assertThat(txStatus()).isEqualTo("CONFIRMING");
        assertThat(balance()).isEqualTo(balanceBefore);
        assertThat(chargeLedgerCount()).isZero();
    }

    // ---------- 확정 실패 ----------

    @Test
    @DisplayName("카드사 거절은 FAILED 로 적고 토스 코드를 details 에 담는다")
    void 카드사_거절() {
        TossError declined = new TossError("REJECT_CARD_COMPANY", "결제 승인이 거절되었습니다.");
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(declined, 403));

        ChargeDeclinedException thrown = (ChargeDeclinedException)
                org.assertj.core.api.Assertions.catchThrowable(this::confirm);

        assertThat(thrown.getCode()).isEqualTo(ChargeErrorCode._DECLINED);
        ReasonDTO reason = thrown.getErrorReasonHttpStatus();
        assertThat(reason.details()).isEqualTo(declined);     // 운영이 거절 사유를 본다

        assertThat(txStatus()).isEqualTo("FAILED");
        assertThat(failureCode()).isEqualTo("REJECT_CARD_COMPANY");
        assertThat(chargeStatus()).isEqualTo("FAILED");
        assertThat(balance()).isEqualTo(balanceBefore);
    }

    @Test
    @DisplayName("실패한 충전은 다시 확정할 수 없다")
    void 실패_후_재확정() {
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(new TossError("INVALID_CARD", "카드 정보 오류"), 400));
        assertThatThrownBy(this::confirm).isInstanceOf(ChargeDeclinedException.class);

        assertThatThrownBy(this::confirm)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_CONFIRMABLE);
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

    /** 이 충전에 달린 CHARGE 원장 수. uk_ledger_ref 가 한 줄만 허용한다 */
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

    private String paymentKeyStored() {
        return jdbc.queryForObject("SELECT pg_payment_key FROM pg_transaction WHERE pg_order_id = ?",
                String.class, orderId);
    }

    private String failureCode() {
        return jdbc.queryForObject("SELECT failure_code FROM pg_transaction WHERE pg_order_id = ?",
                String.class, orderId);
    }

    private String chargeStatus() {
        return jdbc.queryForObject("""
                SELECT c.status FROM wallet_charge c
                  JOIN pg_transaction t ON t.id = c.pg_transaction_id
                 WHERE t.pg_order_id = ?""", String.class, orderId);
    }
}
