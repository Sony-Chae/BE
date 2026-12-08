package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import java.util.ArrayList;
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
 * 결제 동시성 검증. <b>불변조건이 깨지지 않는지를 예/아니오로 묻는다</b> (수치 측정은 k6 쪽).
 *
 * <p>테스트에 {@code @Transactional} 을 붙이지 않는다 — 별 스레드는 다른 트랜잭션이라
 * 테스트 트랜잭션의 데이터를 보지 못한다. 세팅·정리를 직접 한다.
 *
 * <p>CountDownLatch 를 두 개 쓴다. ready 로 전원이 준비될 때까지 기다리고 start 로 일제히
 * 출발시킨다. 이게 없으면 스레드가 순차 실행돼 경합이 아예 생기지 않는다.
 *
 * <p>커넥션 풀이 10개라 스레드를 더 띄워도 동시 DB 작업은 10개까지다. Lost Update 는
 * 두 건만 겹쳐도 발생하므로 재현에는 충분하다.
 */
@SpringBootTest
@DisplayName("결제 동시성")
class PaymentConcurrencyTest {

    private static final int SHIPPING_FEE = 3_000;

    @Autowired PaymentService paymentService;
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
    }

    @Test
    @DisplayName("잔액이 부족하면 가능한 건수만 결제된다 — balance == Σ ledger")
    void 잔액_동시_차감() throws Exception {
        int orderTotal = unitPrice + SHIPPING_FEE;
        int affordable = 3;
        setWallet(orderTotal * affordable);              // 딱 3건만 낼 수 있는 잔액
        setStock(1_000);                                 // 재고는 넉넉히 (잔액만 경합시킨다)

        List<Long> orderIds = createOrders(10);
        int success = payConcurrently(orderIds);

        assertThat(success).isEqualTo(affordable);
        assertThat(balance()).isZero();
        assertThat(balance()).isEqualTo(ledgerSum());    // P4 — 스냅샷 == 원장 합계
        assertThat(paidOrderCount()).isEqualTo(affordable);
    }

    @Test
    @DisplayName("같은 주문을 동시에 결제해도 한 번만 성공한다")
    void 이중_결제_차단() throws Exception {
        setWallet(10_000_000);
        setStock(1_000);

        Long orderId = createOrders(1).getFirst();
        List<Long> sameOrder = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            sameOrder.add(orderId);
        }

        int success = payConcurrently(sameOrder);

        assertThat(success).isEqualTo(1);
        assertThat(paidPaymentCount(orderId)).isEqualTo(1);
        assertThat(balance()).isEqualTo(10_000_000 - (unitPrice + SHIPPING_FEE));
        assertThat(balance()).isEqualTo(ledgerSum());                // P4 — CHARGE 세팅분 + PAYMENT 1건
    }

    @Test
    @DisplayName("재고보다 많이 팔리지 않는다 — 차감 합계 == 결제된 주문 수량")
    void 재고_초과_판매_차단() throws Exception {
        setWallet(10_000_000);
        int stock = 3;
        setStock(stock);

        List<Long> orderIds = createOrders(10);
        int success = payConcurrently(orderIds);

        assertThat(success).isEqualTo(stock);
        assertThat(stockQuantity()).isZero();
        assertThat(historyDeducted()).isEqualTo(stock);               // P6
        assertThat(historyDeducted()).isEqualTo(paidOrderQuantity());
    }

    // ---------- 도우미 ----------

    /** 전원 준비 후 일제히 출발시킨다. 반환값은 성공 건수. */
    private int payConcurrently(List<Long> orderIds) throws Exception {
        int n = orderIds.size();
        ExecutorService pool = Executors.newFixedThreadPool(n);
        CountDownLatch ready = new CountDownLatch(n);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(n);
        AtomicInteger success = new AtomicInteger();

        PaymentRequest request = new PaymentRequest(PaymentMethod.WALLET, null);
        for (Long orderId : orderIds) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    paymentService.pay(userId, orderId, request);
                    success.incrementAndGet();
                } catch (Exception ignored) {
                    // 잔액·재고 부족이나 이중 결제 거절이 정상이다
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

    private List<Long> createOrders(int count) {
        OrderCreateRequest request =
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)));
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            ids.add(orderService.create(userId, request).orderId());
        }
        return ids;
    }

    private void setWallet(int balance) {
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, ?)", userId, balance);
        // 세팅 금액과 같은 CHARGE 원장을 넣어 balance == Σ ledger 기준선을 맞춘다
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', ?, ?, 'WALLET_CHARGE', ?)", userId, balance, balance, userId);
    }

    private void setStock(int quantity) {
        jdbc.update("UPDATE stock SET quantity = ? WHERE product_id = ?", quantity, productId);
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM wallet WHERE user_id = ?", Integer.class, userId);
    }

    private int ledgerSum() {
        return jdbc.queryForObject("SELECT COALESCE(SUM(amount), 0) FROM wallet_ledger WHERE user_id = ?",
                Integer.class, userId);
    }

    private int paidOrderCount() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM orders WHERE status = 'PAID'", Integer.class);
    }

    private int paidPaymentCount(Long orderId) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM order_payment WHERE order_id = ? AND status = 'PAID'",
                Integer.class, orderId);
    }

    private int stockQuantity() {
        return jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productId);
    }

    private int historyDeducted() {
        return jdbc.queryForObject(
                "SELECT COALESCE(-SUM(delta), 0) FROM stock_history WHERE product_id = ?", Integer.class, productId);
    }

    private int paidOrderQuantity() {
        return jdbc.queryForObject(
                "SELECT COALESCE(SUM(oi.quantity), 0) FROM order_item oi JOIN orders o ON o.id = oi.order_id "
                        + "WHERE o.status = 'PAID' AND oi.product_id = ?", Integer.class, productId);
    }
}
