package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import com.sonchae.payment.exception.ChargeDeclinedException;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossError;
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
 * 토스 바로결제. 잔액 결제와 다른 점은 <b>외부 승인이 끼어 시작과 완료가 벌어진다</b>는 것이고,
 * 그래서 <b>재고를 승인 전에 점유한다</b>.
 *
 * <p>가장 중요한 단정 둘이다.
 * <pre>
 * 확정 거절      점유를 풀어준다           돈이 안 움직였으니 재고를 들고 있을 이유가 없다
 * 결과 미확정     점유를 풀지 않는다        승인됐을 수 있는데 풀면 이중 판매가 된다
 * </pre>
 *
 * <p>그리고 바로결제는 잔액을 거치지 않으므로 <b>원장이 변하지 않아야</b> 한다.
 */
@SpringBootTest
// 대사 배치가 테스트 중에 돌면 CONFIRMING 행을 만료시켜 비결정적이 된다
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("토스 바로결제")
class PgPaymentTest {

    private static final int INITIAL_STOCK = 50;

    @Autowired PaymentService paymentService;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private Long otherUserId;
    private Long productId;
    private Long orderId;
    private String paymentKey;
    private int amount;
    private int ledgerSumBefore;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        otherUserId = jdbc.queryForObject("SELECT id FROM users ORDER BY id DESC LIMIT 1", Long.class);
        productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1",
                Long.class);
        jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", INITIAL_STOCK, productId);

        paymentKey = "test_key_" + UUID.randomUUID();
        orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
        amount = jdbc.queryForObject("SELECT total_amount FROM orders WHERE id = ?", Integer.class, orderId);
        ledgerSumBefore = ledgerSum();
    }

    private PaymentResponse start() {
        return paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
    }

    private PaymentResponse confirm() {
        return paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, amount));
    }

    private TossPaymentResponse done() {
        return new TossPaymentResponse(paymentKey, pgOrderId(), "DONE", amount, amount, "KRW",
                OffsetDateTime.parse("2026-12-11T17:00:00+09:00"), "카드", null, "{}");
    }

    // ---------- 시작: 재고 점유 ----------

    @Test
    @DisplayName("결제를 시작하면 재고가 점유된다 — 승인 전에 확보한다")
    void 시작하면_점유된다() {
        PaymentResponse response = start();

        assertThat(response.status()).hasToString("READY");
        assertThat(response.pgOrderId()).isNotBlank();
        assertThat(response.balanceAfter()).isNull();              // 잔액을 거치지 않는다
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);  // 점유됐다
        assertThat(reservedCount()).isEqualTo(1);                  // ORDER_RESERVED 이력
        assertThat(orderStatus()).isEqualTo("PENDING");            // 아직 결제 안 됐다
        assertThat(pgStatus()).isEqualTo("REQUESTED");
    }

    @Test
    @DisplayName("재고가 부족하면 전체가 롤백된다 — 거래 기록도 점유도 남지 않는다")
    void 재고_부족() {
        jdbc.update("UPDATE stock SET quantity = 0 WHERE product_id = ?", productId);

        assertThatThrownBy(this::start)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(StockErrorCode._OUT_OF_STOCK);

        assertThat(pgTransactionCount()).isZero();      // pg_transaction 이 안 남는다
        assertThat(paymentCount()).isZero();            // order_payment 도
        assertThat(stockQuantity()).isZero();           // 재고도 그대로
    }

    @Test
    @DisplayName("만료된 주문서로는 결제를 시작할 수 없다")
    void 만료된_주문서() {
        jdbc.update("UPDATE orders SET expires_at = NOW(6) - INTERVAL 1 MINUTE WHERE id = ?", orderId);

        assertThatThrownBy(this::start).isInstanceOf(GeneralException.class);

        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 점유되지 않았다
    }

    // ---------- 확정 ----------

    @Test
    @DisplayName("승인되면 주문이 PAID 가 되고 재고는 그대로다 — 이미 점유 때 차감됐다")
    void 승인_성공() {
        start();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(done());

        PaymentResponse response = confirm();

        assertThat(response.status()).hasToString("PAID");
        assertThat(orderStatus()).isEqualTo("PAID");
        assertThat(pgStatus()).isEqualTo("APPROVED");
        assertThat(paymentStatus()).isEqualTo("PAID");
        // 재고는 확정 단계에서 변하지 않는다. 점유 이력 한 줄만 남는다
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
        assertThat(reservedCount()).isEqualTo(1);
        assertThat(releasedCount()).isZero();
        // 잔액을 거치지 않으므로 원장이 변하지 않는다 (P4)
        assertThat(ledgerSum()).isEqualTo(ledgerSumBefore);
    }

    @Test
    @DisplayName("만료된 주문서도 확정은 된다 — 이미 승인받은 돈이 있으면 주문을 성립시킨다")
    void 만료_후_확정() {
        start();
        jdbc.update("UPDATE orders SET expires_at = NOW(6) - INTERVAL 1 MINUTE WHERE id = ?", orderId);
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(done());

        confirm();

        assertThat(orderStatus()).isEqualTo("PAID");
    }

    @Test
    @DisplayName("확정 거절되면 점유를 풀어준다 — 돈이 안 움직였다")
    void 확정_거절() {
        start();
        TossError declined = new TossError("REJECT_CARD_COMPANY", "결제 승인이 거절되었습니다.");
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(declined, 403));

        assertThatThrownBy(this::confirm).isInstanceOf(ChargeDeclinedException.class);

        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);   // 원복됐다
        assertThat(releasedCount()).isEqualTo(1);               // ORDER_RELEASED 이력
        assertThat(historyNetDelta()).isZero();                 // 점유 -1 + 해제 +1
        assertThat(orderStatus()).isEqualTo("PENDING");
        assertThat(pgStatus()).isEqualTo("FAILED");
        assertThat(paymentStatus()).isEqualTo("FAILED");
    }

    @Test
    @DisplayName("결과를 모르면 점유를 풀지 않는다 — 승인됐을 수 있고 풀면 이중 판매다")
    void 결과_미확정() {
        start();
        given(tossClient.confirm(anyString(), anyString(), anyInt()))
                .willThrow(new TossApiException(new TossError("COMMON_ERROR", "일시적 오류"), 500));

        assertThatThrownBy(this::confirm)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(PaymentErrorCode._PG_UNAVAILABLE);

        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);   // 점유 유지
        assertThat(releasedCount()).isZero();
        assertThat(pgStatus()).isEqualTo("CONFIRMING");             // 대사 대상
        assertThat(paymentKeyStored()).isEqualTo(paymentKey);       // 조회 수단이 저장됐다
        assertThat(orderStatus()).isEqualTo("PENDING");
    }

    @Test
    @DisplayName("이미 결제된 주문을 다시 확정하면 200 — 토스를 다시 부르지 않는다")
    void 멱등_재확정() {
        start();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willReturn(done());
        confirm();

        PaymentResponse again = confirm();

        assertThat(again.status()).hasToString("PAID");
        verify(tossClient).confirm(anyString(), anyString(), anyInt());   // 한 번만
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);
    }

    @Test
    @DisplayName("금액이 위조되면 토스를 부르지 않는다")
    void 금액_위조() {
        start();

        assertThatThrownBy(() -> paymentService.confirmPg(userId, orderId,
                new ChargeConfirmRequest(paymentKey, amount * 10)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._AMOUNT_MISMATCH);

        verify(tossClient, never()).confirm(anyString(), anyString(), anyInt());
        assertThat(pgStatus()).isEqualTo("REQUESTED");
    }

    @Test
    @DisplayName("남의 주문은 404")
    void 남의_주문() {
        assumeTrue(!userId.equals(otherUserId), "사용자가 2명 이상이어야 한다");
        start();

        assertThatThrownBy(() -> paymentService.confirmPg(otherUserId, orderId,
                new ChargeConfirmRequest(paymentKey, amount)))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ChargeErrorCode._NOT_FOUND);
    }

    // ---------- 조회 도우미 ----------

    private String pgOrderId() {
        return jdbc.queryForObject("""
                SELECT t.pg_order_id FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productId);
    }

    private int reservedCount() {
        return countHistory("ORDER_RESERVED");
    }

    private int releasedCount() {
        return countHistory("ORDER_RELEASED");
    }

    private int countHistory(String reason) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM stock_history WHERE product_id = ? AND ref_id = ? AND reason = ?",
                Integer.class, productId, orderId, reason);
    }

    private int historyNetDelta() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(delta),0) FROM stock_history WHERE ref_id = ?",
                Integer.class, orderId);
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private String orderStatus() {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    private String pgStatus() {
        return jdbc.queryForObject("""
                SELECT t.status FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String paymentStatus() {
        return jdbc.queryForObject(
                "SELECT status FROM order_payment WHERE order_id = ? ORDER BY id DESC LIMIT 1",
                String.class, orderId);
    }

    private String paymentKeyStored() {
        return jdbc.queryForObject("""
                SELECT t.pg_payment_key FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private int pgTransactionCount() {
        return jdbc.queryForObject("""
                SELECT COUNT(*) FROM pg_transaction t
                  JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ?""", Integer.class, orderId);
    }

    private int paymentCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_payment WHERE order_id = ?",
                Integer.class, orderId);
    }
}
