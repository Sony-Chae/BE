package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.OffsetDateTime;
import java.util.List;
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
 * 승인 전이의 가드. <b>{@code CONFIRMING → APPROVED} 만 허용한다.</b>
 *
 * <p>가드가 없으면 끝난 거래를 승인으로 되돌릴 수 있다. 토스 호출은 트랜잭션 밖이라
 * 그 사이에 대사·웹훅·취소가 같은 거래를 확정할 수 있고, 뒤늦게 도착한 승인 응답이
 * 그 상태를 덮어쓴다 — 거래는 FAILED 인데 주문은 PAID 가 된다.
 *
 * <p>그 창을 재현하려고 <b>토스 응답 직전에 DB 상태를 바꾼다</b>.
 * 실제로 경합이 일어나는 지점이 정확히 거기다.
 *
 * <p>검사 대상은 두 가지다 — ① SQL 의 출발 상태 조건 ② 호출부의 적용 행 수 확인.
 * 둘 중 하나만 있으면 이 테스트가 실패한다. 조건이 없으면 승인이 반영되고,
 * 행 수를 안 보면 거래는 그대로인데 주문·잔액만 바뀐다.
 */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("승인 상태 전이")
class ApprovalTransitionTest {

    private static final int AMOUNT = 10_000;

    @Autowired ChargeService chargeService;
    @Autowired PaymentService paymentService;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private String paymentKey;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        paymentKey = "test_key_" + UUID.randomUUID();
    }

    // ---------- 충전 ----------

    @Test
    @DisplayName("이미 확정된 충전에는 승인을 반영하지 않는다 — 잔액이 늘지 않는다")
    void 끝난_충전은_승인으로_되돌아가지_않는다() {
        String orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
        int balanceBefore = balance();

        // 토스가 DONE 을 주지만, 그 응답을 받기 직전에 다른 쪽이 FAILED 로 확정했다
        closeTransactionDuringConfirm(orderId, donePayment(orderId));

        assertThatThrownBy(() -> chargeService.confirm(userId, orderId,
                new ChargeConfirmRequest(paymentKey, AMOUNT)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_CONFIRMABLE);

        assertThat(balance()).isEqualTo(balanceBefore);            // 돈이 늘지 않았다
        assertThat(pgStatus(orderId)).isEqualTo("FAILED");         // 덮어쓰지 않았다
        assertThat(chargeStatus(orderId)).isEqualTo("READY");      // DONE 으로 안 넘어갔다
        assertThat(ledgerCount(orderId)).isZero();
    }

    @Test
    @DisplayName("정상 경로는 그대로 반영된다 — 가드가 CONFIRMING 을 막지 않는다")
    void 정상_승인은_반영된다() {
        String orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
        int balanceBefore = balance();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(donePayment(orderId));

        chargeService.confirm(userId, orderId, new ChargeConfirmRequest(paymentKey, AMOUNT));

        assertThat(balance()).isEqualTo(balanceBefore + AMOUNT);
        assertThat(pgStatus(orderId)).isEqualTo("APPROVED");
        assertThat(chargeStatus(orderId)).isEqualTo("DONE");
    }

    // ---------- 바로결제 ----------

    @Test
    @DisplayName("이미 확정된 결제에는 승인을 반영하지 않는다 — 주문이 PAID 가 되지 않는다")
    void 끝난_결제는_승인으로_되돌아가지_않는다() {
        Long productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1",
                Long.class);
        Long orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
        int amount = jdbc.queryForObject("SELECT total_amount FROM orders WHERE id = ?",
                Integer.class, orderId);
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
        String pgOrderId = pgOrderIdOf(orderId);

        closeTransactionDuringConfirm(pgOrderId, donePayment(pgOrderId, amount));

        assertThatThrownBy(() -> paymentService.confirmPg(userId, orderId,
                new ChargeConfirmRequest(paymentKey, amount)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_CONFIRMABLE);

        assertThat(orderStatus(orderId)).isEqualTo("PENDING");     // PAID 가 되지 않았다
        assertThat(pgStatus(pgOrderId)).isEqualTo("FAILED");
        assertThat(paymentStatus(orderId)).isEqualTo("READY");
    }

    // ---------- 도우미 ----------

    /** 토스가 응답을 주기 직전에 다른 쪽이 거래를 끝낸 상황. 외부 호출은 트랜잭션 밖이라 가능하다. */
    private void closeTransactionDuringConfirm(String pgOrderId, TossPaymentResponse response) {
        willAnswer(invocation -> {
            jdbc.update("UPDATE pg_transaction SET status = 'FAILED' WHERE pg_order_id = ?", pgOrderId);
            return response;
        }).given(tossClient).confirm(anyString(), anyString(), anyInt());
    }

    private TossPaymentResponse donePayment(String pgOrderId) {
        return donePayment(pgOrderId, AMOUNT);
    }

    private TossPaymentResponse donePayment(String pgOrderId, int amount) {
        return new TossPaymentResponse(paymentKey, pgOrderId, "DONE", amount, amount, "KRW",
                OffsetDateTime.parse("2026-12-13T01:00:00+09:00"), "카드", null, "{\"status\":\"DONE\"}");
    }

    private String pgOrderIdOf(Long orderId) {
        return jdbc.queryForObject("""
                SELECT t.pg_order_id FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String pgStatus(String pgOrderId) {
        return jdbc.queryForObject("SELECT status FROM pg_transaction WHERE pg_order_id = ?",
                String.class, pgOrderId);
    }

    private String chargeStatus(String pgOrderId) {
        return jdbc.queryForObject("""
                SELECT c.status FROM wallet_charge c
                  JOIN pg_transaction t ON t.id = c.pg_transaction_id
                 WHERE t.pg_order_id = ?""", String.class, pgOrderId);
    }

    private String orderStatus(Long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    private String paymentStatus(Long orderId) {
        return jdbc.queryForObject(
                "SELECT status FROM order_payment WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                String.class, orderId);
    }

    private int ledgerCount(String pgOrderId) {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM wallet_ledger l
                  JOIN wallet_charge c ON c.id = l.ref_id AND l.ref_type = 'WALLET_CHARGE'
                  JOIN pg_transaction t ON t.id = c.pg_transaction_id
                 WHERE t.pg_order_id = ?""", Integer.class, pgOrderId);
    }

    private int balance() {
        Integer balance = jdbc.queryForObject(
                "SELECT COALESCE((SELECT balance FROM wallet WHERE user_id = ?), 0)",
                Integer.class, userId);
        return balance == null ? 0 : balance;
    }
}
