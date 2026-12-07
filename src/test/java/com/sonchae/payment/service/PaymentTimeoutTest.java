package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 트랜잭션 타임아웃 검증 — <b>상한에 걸렸을 때 전부 롤백되고 실패가 기록되는지</b>.
 *
 * <p>상한이 없으면 문장마다 락을 기다려(MyBatis {@code default-statement-timeout: 5})
 * 한 트랜잭션이 수십 초간 커넥션을 쥔다. 풀이 10개라 인기 상품 하나의 재고 경합이
 * 서비스 전체를 세운다. {@code @Transactional(timeout = 3)} 으로 묶었다.
 *
 * <p>재현 방법: <b>별도 커넥션</b>에서 {@code SELECT ... FOR UPDATE} 로 wallet 행을 잡아두고
 * 커밋하지 않는다. 결제의 차감 UPDATE 가 그 락을 기다리다 상한에 걸린다.
 * {@code innodb_lock_wait_timeout} 기본값이 50초라 우리 상한이 먼저 발동한다.
 */
@SpringBootTest
@DisplayName("결제 트랜잭션 타임아웃")
class PaymentTimeoutTest {

    private static final int SHIPPING_FEE = 3_000;
    private static final int TX_TIMEOUT_SECONDS = 3;

    @Autowired PaymentService paymentService;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;
    @Autowired DataSource dataSource;

    private Long userId;
    private Long productId;
    private int unitPrice;

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM wallet_ledger");
        jdbc.update("DELETE FROM wallet");
        jdbc.update("DELETE FROM stock_history");
        jdbc.update("DELETE FROM order_payment");
        jdbc.update("DELETE FROM order_item");
        jdbc.update("DELETE FROM orders");

        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1", Long.class);
        unitPrice = jdbc.queryForObject(
                "SELECT COALESCE(d.discounted_price, p.price) FROM product p "
                        + "LEFT JOIN product_discount d ON d.product_id = p.id WHERE p.id = ?",
                Integer.class, productId);

        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 10000000)", userId);
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', 10000000, 10000000, 'WALLET_CHARGE', ?)", userId, userId);
        jdbc.update("UPDATE stock SET quantity = 1000 WHERE product_id = ?", productId);
    }

    @Test
    @DisplayName("락 대기로 상한에 걸리면 503 + 전부 롤백 + 시도가 FAILED 로 남는다")
    void 타임아웃_롤백과_실패기록() throws Exception {
        Long orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();

        int balanceBefore = balance();
        int stockBefore = stockQuantity();
        long startedAt = System.nanoTime();

        // 다른 커넥션이 wallet 행을 잡고 놓지 않는다 (try-with-resources 로 테스트 끝에 롤백·반납)
        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (Statement st = blocker.createStatement()) {
                st.execute("SELECT balance FROM wallet WHERE user_id = " + userId + " FOR UPDATE");
            }

            assertThatThrownBy(() -> paymentService.pay(
                    userId, orderId, new PaymentRequest(PaymentMethod.WALLET, null)))
                    .isInstanceOf(GeneralException.class)
                    .extracting(e -> ((GeneralException) e).getCode())
                    .isEqualTo(PaymentErrorCode._PAYMENT_UNAVAILABLE);

            blocker.rollback();
        }

        long elapsedSeconds = (System.nanoTime() - startedAt) / 1_000_000_000L;

        // 상한이 실제로 끊었다 — 문장 타임아웃(5초)이나 innodb_lock_wait_timeout(50초)이 아니다
        assertThat(elapsedSeconds).isLessThan(TX_TIMEOUT_SECONDS + 2L);

        // TX2 가 통째로 롤백됐다
        assertThat(balance()).isEqualTo(balanceBefore);
        assertThat(balance()).isEqualTo(ledgerSum());
        assertThat(stockQuantity()).isEqualTo(stockBefore);
        assertThat(ledgerCount("PAYMENT")).isZero();
        assertThat(historyCount()).isZero();

        // 주문은 PENDING 그대로 — 재시도가 안전하다
        assertThat(orderStatus(orderId)).isEqualTo("PENDING");

        // TX3 가 별도로 커밋됐다 — PENDING 으로 남지 않는다
        assertThat(paymentStatus(orderId)).isEqualTo("FAILED");
        assertThat(paymentFailCode(orderId)).isEqualTo("PAYMENT503-UNAVAILABLE");
    }

    @Test
    @DisplayName("타임아웃 뒤 재시도하면 정상 결제된다")
    void 타임아웃_후_재시도() throws Exception {
        Long orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
        PaymentRequest request = new PaymentRequest(PaymentMethod.WALLET, null);

        try (Connection blocker = dataSource.getConnection()) {
            blocker.setAutoCommit(false);
            try (Statement st = blocker.createStatement()) {
                st.execute("SELECT balance FROM wallet WHERE user_id = " + userId + " FOR UPDATE");
            }
            assertThatThrownBy(() -> paymentService.pay(userId, orderId, request))
                    .isInstanceOf(GeneralException.class);
            blocker.rollback();
        }

        // 락이 풀린 뒤 같은 주문을 다시 결제한다
        int amount = unitPrice + SHIPPING_FEE;
        int balanceBefore = balance();

        paymentService.pay(userId, orderId, request);

        assertThat(orderStatus(orderId)).isEqualTo("PAID");
        assertThat(balance()).isEqualTo(balanceBefore - amount);
        assertThat(balance()).isEqualTo(ledgerSum());
        // 시도 2건: 첫 번째 FAILED, 두 번째 PAID
        assertThat(paymentCount(orderId)).isEqualTo(2);
        assertThat(paymentCount(orderId, "FAILED")).isEqualTo(1);
        assertThat(paymentCount(orderId, "PAID")).isEqualTo(1);
    }

    // ---------- 도우미 ----------

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM wallet WHERE user_id = ?", Integer.class, userId);
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private int ledgerCount(String type) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM wallet_ledger WHERE user_id = ? AND type = ?",
                Integer.class, userId, type);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productId);
    }

    private int historyCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM stock_history WHERE product_id = ?",
                Integer.class, productId);
    }

    private String orderStatus(Long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }

    private String paymentStatus(Long orderId) {
        return jdbc.queryForObject("SELECT status FROM order_payment WHERE order_id = ?", String.class, orderId);
    }

    private String paymentFailCode(Long orderId) {
        return jdbc.queryForObject("SELECT fail_code FROM order_payment WHERE order_id = ?", String.class, orderId);
    }

    private int paymentCount(Long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_payment WHERE order_id = ?", Integer.class, orderId);
    }

    private int paymentCount(Long orderId, String status) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_payment WHERE order_id = ? AND status = ?",
                Integer.class, orderId, status);
    }
}
