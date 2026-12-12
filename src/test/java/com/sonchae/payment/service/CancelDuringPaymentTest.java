package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.toss.TossApiException;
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
 * 결제 진행 중 주문 취소. <b>취소와 승인은 동시에 성공할 수 없다.</b>
 *
 * <p>막지 않으면 이런 상태가 생긴다 — 토스는 승인했는데 주문이 CANCELED 여서
 * {@code markPaidFromPg} 가 0행이 되고, 어느 상태로도 끝낼 수 없다.
 * 돈은 받았고 주문은 없다.
 *
 * <p>그래서 취소는 {@code REQUESTED} 인 거래만 끝낸다. {@code CONFIRMING} 은
 * 이미 토스에 보냈을 수 있어 돈이 움직였는지 아는 쪽(confirm·대사)이 끝내야 한다.
 */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("결제 진행 중 취소")
class CancelDuringPaymentTest {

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
    }

    private void startPg() {
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
    }

    @Test
    @DisplayName("결제 시작 후 취소하면 점유가 즉시 풀린다 — 대사를 기다리지 않는다")
    void 이탈_후_취소() {
        startPg();
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);

        orderCancelService.cancel(userId, orderId);

        assertThat(orderStatus()).isEqualTo("CANCELED");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);      // 즉시 풀렸다
        assertThat(pgStatus()).isEqualTo("EXPIRED");
        assertThat(releasedCount()).isEqualTo(1);
        assertThat(historyNetDelta()).isZero();                    // 점유 -1 + 해제 +1
    }

    @Test
    @DisplayName("결제 시작을 두 번 했으면 점유를 둘 다 푼다 — 최근 한 건만 풀면 나머지가 남는다")
    void 중복_시작도_모두_해제() {
        startPg();
        startPg();
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 2);   // 두 번 점유됐다

        orderCancelService.cancel(userId, orderId);

        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);
        assertThat(releasedCount()).isEqualTo(2);
        assertThat(historyNetDelta()).isZero();
        assertThat(expiredCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("승인이 진행 중이면 취소를 거절한다 — 돈이 움직였을 수 있다")
    void 승인_진행_중에는_거절() {
        startPg();
        // confirm 이 claim 까지 하고 토스 응답을 못 받은 상태를 만든다 (CONFIRMING)
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(null, null));
        try {
            paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
        } catch (RuntimeException ignored) {
            // 503 이 정상이다
        }
        assertThat(pgStatus()).isEqualTo("CONFIRMING");

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS);

        // 아무것도 바뀌지 않았다 — 점유 유지, 주문 유지
        assertThat(orderStatus()).isEqualTo("PENDING");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
        assertThat(releasedCount()).isZero();
        assertThat(pgStatus()).isEqualTo("CONFIRMING");
    }

    @Test
    @DisplayName("거절될 때 앞서 푼 재고까지 롤백된다 — 절반만 풀린 상태를 만들지 않는다")
    void 부분_해제가_없다() {
        startPg();            // 1회차 — REQUESTED 로 남는다
        startPg();            // 2회차 — 이쪽을 CONFIRMING 으로 만든다
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 2);

        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(null, null));
        try {
            paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
        } catch (RuntimeException ignored) {
            // 최근 시도(2회차)가 CONFIRMING 이 된다
        }

        assertThatThrownBy(() -> orderCancelService.cancel(userId, orderId))
                .isInstanceOf(GeneralException.class);

        // 1회차를 먼저 풀었더라도 2회차에서 거절돼 전체가 되돌아간다
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 2);
        assertThat(releasedCount()).isZero();
        assertThat(orderStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("잔액 결제 주문의 취소는 영향받지 않는다")
    void 잔액_결제_주문() {
        // PG 거래가 없으므로 끝낼 것이 없다
        orderCancelService.cancel(userId, orderId);

        assertThat(orderStatus()).isEqualTo("CANCELED");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 점유한 적이 없다
        assertThat(releasedCount()).isZero();
    }

    @Test
    @DisplayName("승인 완료 후에는 토스 취소로 끝난다 — terminate 가 아니라 cancel 경로다")
    void 승인_후_취소는_환불() {
        approve();
        assertThat(orderStatus()).isEqualTo("PAID");

        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willReturn(canceledPayment());

        orderCancelService.cancel(userId, orderId);

        assertThat(orderStatus()).isEqualTo("CANCELED");
        assertThat(pgStatus()).isEqualTo("CANCELED");
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 점유했던 재고가 돌아왔다
        // 점유 해제(ORDER_RELEASED)가 아니라 취소 복구(ORDER_CANCELED)로 남는다
        assertThat(releasedCount()).isZero();
        assertThat(canceledHistoryCount()).isEqualTo(1);
    }

    private void approve() {
        startPg();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(
                new TossPaymentResponse(paymentKey, pgOrderId(), "DONE", amount, amount, "KRW",
                        OffsetDateTime.parse("2026-12-12T16:00:00+09:00"), "카드", null, "{}"));
        paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
    }

    private TossPaymentResponse canceledPayment() {
        return new TossPaymentResponse(paymentKey, pgOrderId(), "CANCELED", amount, 0, "KRW",
                OffsetDateTime.parse("2026-12-12T16:00:00+09:00"), "카드", null, "{}");
    }

    private int canceledHistoryCount() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_history WHERE ref_id = ? AND reason = 'ORDER_CANCELED'",
                Integer.class, orderId);
    }

    // ---------- 조회 도우미 ----------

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

    private int expiredCount() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? AND t.status = 'EXPIRED'""", Integer.class, orderId);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?",
                Integer.class, productId);
    }

    private int releasedCount() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_history WHERE ref_id = ? AND reason = 'ORDER_RELEASED'",
                Integer.class, orderId);
    }

    private int historyNetDelta() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(delta),0) FROM stock_history WHERE ref_id = ?",
                Integer.class, orderId);
    }

    private String orderStatus() {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }
}
