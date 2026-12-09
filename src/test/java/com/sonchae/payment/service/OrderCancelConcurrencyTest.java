package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import java.util.List;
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

/**
 * 주문 취소 동시성 검증. 취소는 행위이고 환불은 그 수단이다 —
 * PAID 주문을 취소하면 잔액·재고가 복구된다.
 *
 * <p><b>이중 환불은 이중 결제보다 위험하다</b> —
 * 이중 결제는 우리가 더 받지만, 이중 환불은 받지 않은 돈을 내준다.
 *
 * <p>방어가 두 겹이다.
 * <pre>
 * 1차  orders 조건부 UPDATE (WHERE status='PAID')   적용 행 0 → 409
 * 2차  uk_ledger_ref ('ORDER', orderId, 'REFUND')   duplicate key → 롤백
 * </pre>
 */
@SpringBootTest
@DisplayName("주문 취소·환불 동시성")
class OrderCancelConcurrencyTest {

    private static final int SHIPPING_FEE = 3_000;
    private static final int INITIAL_BALANCE = 1_000_000;
    private static final int INITIAL_STOCK = 100;

    @Autowired PaymentService paymentService;
    @Autowired OrderCancelService orderCancelService;
    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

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
        jdbc.update("DELETE FROM cart_item");

        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
        productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id ORDER BY p.id LIMIT 1", Long.class);
        unitPrice = jdbc.queryForObject(
                "SELECT COALESCE(d.discounted_price, p.price) FROM product p "
                        + "LEFT JOIN product_discount d ON d.product_id = p.id WHERE p.id = ?",
                Integer.class, productId);

        jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", INITIAL_STOCK, productId);
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, ?)", userId, INITIAL_BALANCE);
        // 세팅 금액과 같은 CHARGE 원장을 넣어 balance == Σ ledger 기준선을 맞춘다
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', ?, ?, 'WALLET_CHARGE', ?)",
                userId, INITIAL_BALANCE, INITIAL_BALANCE, userId);
    }

    @Test
    @DisplayName("동시에 취소해도 한 번만 환불된다 — 받지 않은 돈을 내주지 않는다")
    void 이중_환불_차단() throws Exception {
        Long orderId = createPaidOrder();
        int paidAmount = unitPrice + SHIPPING_FEE;

        int success = cancelConcurrently(orderId, 10);

        assertThat(success).isEqualTo(1);
        assertThat(balance()).isEqualTo(INITIAL_BALANCE);                 // 결제분이 정확히 한 번 복구
        assertThat(balance()).isEqualTo(ledgerSum());                     // R4
        assertThat(refundLedgerCount(orderId)).isEqualTo(1);              // R2 — 원장 한 줄
        assertThat(paidAmount).isEqualTo(refundLedgerAmount(orderId));    // R3 — 받은 금액만큼
    }

    @Test
    @DisplayName("취소 후 재고가 정확히 복구된다 — 순변동 0")
    void 재고_복구() throws Exception {
        Long orderId = createPaidOrder();
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK - 1);

        int success = cancelConcurrently(orderId, 10);

        assertThat(success).isEqualTo(1);
        assertThat(stockQuantity()).isEqualTo(INITIAL_STOCK);             // R5
        assertThat(historyNetDelta()).isZero();                           // 차감 -1 + 복구 +1
    }

    @Test
    @DisplayName("취소해도 결제 기록은 남는다 — 삭제가 아니라 반대 거래다")
    void 결제_기록_보존() throws Exception {
        Long orderId = createPaidOrder();
        cancelConcurrently(orderId, 1);

        // order_payment 는 지워지지 않고 CANCELED 로 바뀐다. 금액도 그대로다
        assertThat(paymentCount(orderId)).isEqualTo(1);
        assertThat(canceledPaymentAmount(orderId)).isEqualTo(unitPrice + SHIPPING_FEE);
        // 원장에 PAYMENT 와 REFUND 두 줄이 남는다
        assertThat(ledgerCount(orderId)).isEqualTo(2);
    }

    // ---------- 도우미 ----------

    private Long createPaidOrder() {
        Long orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.WALLET, null));
        return orderId;
    }

    /** 전원 준비 후 일제히 취소를 시도한다. 반환값은 성공 건수. */
    private int cancelConcurrently(Long orderId, int n) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(n);
        AtomicInteger success = new AtomicInteger();

        for (int i = 0; i < n; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    orderCancelService.cancel(userId, orderId);
                    success.incrementAndGet();
                } catch (Exception ignored) {
                    // 두 번째 이후는 409 로 거절되는 것이 정상이다
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await(10, TimeUnit.SECONDS);
        start.countDown();
        done.await(60, TimeUnit.SECONDS);
        pool.shutdownNow();
        return success.get();
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM wallet WHERE user_id = ?", Integer.class, userId);
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private int refundLedgerCount(Long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM wallet_ledger "
                + "WHERE ref_type='ORDER' AND ref_id=? AND type='REFUND'", Integer.class, orderId);
    }

    private int refundLedgerAmount(Long orderId) {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount),0) FROM wallet_ledger "
                + "WHERE ref_type='ORDER' AND ref_id=? AND type='REFUND'", Integer.class, orderId);
    }

    private int ledgerCount(Long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM wallet_ledger WHERE ref_type='ORDER' AND ref_id=?",
                Integer.class, orderId);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productId);
    }

    private int historyNetDelta() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(delta),0) FROM stock_history WHERE product_id = ?",
                Integer.class, productId);
    }

    private int paymentCount(Long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_payment WHERE order_id = ?",
                Integer.class, orderId);
    }

    private int canceledPaymentAmount(Long orderId) {
        return jdbc.queryForObject("SELECT amount FROM order_payment WHERE order_id = ? AND status='CANCELED'",
                Integer.class, orderId);
    }
}
