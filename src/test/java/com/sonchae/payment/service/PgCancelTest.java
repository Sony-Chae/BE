package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.OrderCancelResponse;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossError;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.OffsetDateTime;
import java.util.List;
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
 * 토스 결제의 취소. <b>승인과 순서가 반대다</b> —
 * 처리권만 먼저 잡고(CANCELING), 외부에서 돈이 돌아온 것을 확인한 뒤에 CANCELED 를 적는다.
 *
 * <p>여기서 보는 핵심은 "취소됐나" 가 아니라 <b>취소되지 않았는데 CANCELED 로 적지 않는가</b> 다.
 * 그 방향은 되돌릴 수 없다 — 사용자에게 취소됐다고 말하고 돈은 안 돌려준 상태다.
 *
 * <p>반대 방향(토스는 취소했는데 우리는 APPROVED)은 대사가 고칠 수 있어 덜 위험하다.
 * 그래서 결과를 모를 때는 CANCELING 으로 남긴다.
 */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("토스 결제 취소")
class PgCancelTest {

    private static final int INITIAL_STOCK = 50;

    @Autowired OrderCancelService orderCancelService;
    @Autowired PaymentService paymentService;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private Long productId;
    private Long orderId;
    private String paymentKey;
    private int amount;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1",
                Long.class);
        jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", INITIAL_STOCK, productId);
        paymentKey = "test_key_" + UUID.randomUUID();
        orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
        amount = jdbc.queryForObject("SELECT total_amount FROM orders WHERE id = ?",
                Integer.class, orderId);

        // 승인까지 끝낸 상태에서 시작한다 — 재고는 점유 단계에서 이미 1 깎였다
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(payment("DONE", amount));
        paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
    }

    // ---------- 성공 ----------

    @Test
    @DisplayName("취소가 성공하면 주문·재고·결제 시도가 모두 되돌아간다")
    void 취소_성공() {
        given(tossClient.cancel(anyString(), anyString(), anyString())).willReturn(payment("CANCELED", 0));

        OrderCancelResponse response = orderCancelService.cancel(userId, orderId);

        assertThat(response.refunded()).isTrue();
        assertThat(response.refundedAmount()).isEqualTo(amount);
        assertThat(response.balanceAfter()).isNull();      // 잔액을 거치지 않았다
        assertThat(orderStatus()).isEqualTo("CANCELED");
        assertThat(pgStatus()).isEqualTo("CANCELED");
        assertThat(paymentStatus()).isEqualTo("CANCELED");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
        assertThat(ledgerCount()).isZero();                // 원장에 쓰지 않는다
    }

    @Test
    @DisplayName("ALREADY_CANCELED_PAYMENT(400) 은 성공이다 — 응답만 유실된 재시도다")
    void 이미_취소됨은_성공() {
        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(new TossError("ALREADY_CANCELED_PAYMENT", "이미 취소"), 400));
        // 우리가 저장한 결제키로 조회해서 확인한다 — 응답 본문을 믿지 않는다
        given(tossClient.findByPaymentKey(paymentKey)).willReturn(Optional.of(payment("CANCELED", 0)));

        orderCancelService.cancel(userId, orderId);

        assertThat(orderStatus()).isEqualTo("CANCELED");
        assertThat(pgStatus()).isEqualTo("CANCELED");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
    }

    // ---------- 확정 거절 → 승인 상태로 되돌린다 ----------

    @Test
    @DisplayName("토스가 취소를 거절하면 APPROVED 로 되돌린다 — 주문은 PAID 로 남아 재시도할 수 있다")
    void 거절되면_원복() {
        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(
                        new TossError("NOT_CANCELABLE_PAYMENT", "취소할 수 없는 결제"), 403));

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(PaymentErrorCode._PG_NOT_CANCELABLE);

        assertThat(pgStatus()).isEqualTo("APPROVED");          // CANCELING 에 갇히지 않는다
        assertThat(failureCode()).isEqualTo("NOT_CANCELABLE_PAYMENT");
        assertThat(orderStatus()).isEqualTo("PAID");
        assertThat(paymentStatus()).isEqualTo("PAID");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);   // 재고는 팔린 채로 유지
    }

    // ---------- 결과를 모른다 → CANCELING 으로 남긴다 ----------

    @Test
    @DisplayName("500 이면 CANCELING 으로 남긴다 — 취소됐을 수 있으므로 APPROVED 로 되돌리지 않는다")
    void 서버오류는_미확정() {
        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(new TossError("FAILED_REFUND_PROCESS", "일시 오류"), 500));

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(PaymentErrorCode._PG_UNAVAILABLE);

        assertThat(pgStatus()).isEqualTo("CANCELING");         // 대사가 확정한다
        assertThat(orderStatus()).isEqualTo("PAID");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
    }

    @Test
    @DisplayName("타임아웃도 CANCELING 으로 남긴다 — 돈이 돌아갔는지 모른다")
    void 타임아웃은_미확정() {
        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(null, null));

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class);

        assertThat(pgStatus()).isEqualTo("CANCELING");
        assertThat(orderStatus()).isEqualTo("PAID");
    }

    // ---------- 처리권 ----------

    @Test
    @DisplayName("이미 취소를 처리 중이면 토스를 부르지 않는다 — 재고가 두 번 복구되면 없는 재고가 생긴다")
    void 처리권을_못_잡으면_거절() {
        // 다른 요청이 먼저 처리권을 잡은 상태
        jdbc.update("UPDATE pg_transaction SET status = 'CANCELING' WHERE pg_order_id = ?", pgOrderId());

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(PaymentErrorCode._CANCEL_IN_PROGRESS);

        verify(tossClient, never()).cancel(anyString(), anyString(), anyString());
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
        assertThat(orderStatus()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("이미 취소된 주문은 취소되지 않는다 — 토스를 부르지도 않는다")
    void 이미_취소된_주문() {
        given(tossClient.cancel(anyString(), anyString(), anyString())).willReturn(payment("CANCELED", 0));
        orderCancelService.cancel(userId, orderId);

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class);

        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 두 번 복구되지 않았다
        assertThat(canceledHistoryCount()).isEqualTo(1);
    }

    // ---------- 도우미 ----------

    private TossPaymentResponse payment(String status, int balance) {
        return new TossPaymentResponse(paymentKey, pgOrderId(), status, amount, balance, "KRW",
                OffsetDateTime.parse("2026-12-13T01:00:00+09:00"), "카드", null, "{}");
    }

    private String pgOrderId() {
        return jdbc.queryForObject("""
                SELECT t.pg_order_id FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String pgStatus() {
        return jdbc.queryForObject("""
                SELECT t.status FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String failureCode() {
        return jdbc.queryForObject("""
                SELECT t.failure_code FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String orderStatus() {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    private String paymentStatus() {
        return jdbc.queryForObject(
                "SELECT status FROM order_payment WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                String.class, orderId);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?",
                Integer.class, productId);
    }

    private int canceledHistoryCount() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_history WHERE ref_id = ? AND reason = 'ORDER_CANCELED'",
                Integer.class, orderId);
    }

    /** 바로결제는 잔액을 거치지 않는다 — 취소도 원장에 남으면 balance == Σ ledger 가 깨진다 */
    private int ledgerCount() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM wallet_ledger WHERE ref_type = 'ORDER' AND ref_id = ?",
                Integer.class, orderId);
    }
}
