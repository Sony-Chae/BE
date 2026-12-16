package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willAnswer;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.controller.dto.response.OrderCouponResponse;
import com.sonchae.order.controller.dto.response.OrderItemResponse;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.service.OrderCouponService;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.ReconcileOutcome;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossError;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 주문서에서 고른 쿠폰이 결제·실패·취소를 거치며 한 번만 쓰이고 제대로 돌아오는지 실제 DB 로 확인한다.
 */
@SpringBootTest
@TestPropertySource(properties = "toss.reconcile.enabled=false")
@DisplayName("주문 쿠폰 적용과 결제")
class OrderCouponPaymentTest {

    private static final Long SNACK = 1L;
    private static final Long DRINK = 2L;
    private static final Long MEAT = 3L;
    private static final int BALANCE = 10_000_000;

    @Autowired OrderService orderService;
    @Autowired OrderCouponService orderCouponService;
    @Autowired PaymentService paymentService;
    @Autowired OrderCancelService orderCancelService;
    @Autowired OrderPaymentMapper orderPaymentMapper;
    @Autowired JdbcTemplate jdbc;

    @MockitoBean TossClient tossClient;

    private Long userId;
    private Long otherUserId;
    private Long snack;
    private Long snack2;
    private Long drink;
    private Integer originalBalance;
    private final List<Long> couponIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        List<Long> users = jdbc.queryForList("SELECT id FROM users ORDER BY id LIMIT 2", Long.class);
        userId = users.get(0);
        otherUserId = users.get(1);
        snack = productsOf(SNACK).get(0);
        snack2 = productsOf(SNACK).get(1);
        drink = productsOf(DRINK).get(0);
        originalBalance = jdbc.query("SELECT balance FROM wallet WHERE user_id = ?",
                rs -> rs.next() ? rs.getInt(1) : null, userId);
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, ?) ON DUPLICATE KEY UPDATE balance = ?",
                userId, BALANCE, BALANCE);
    }

    @AfterEach
    void tearDown() {
        for (Long couponId : couponIds) {
            jdbc.update("UPDATE order_item SET coupon_history_id = NULL WHERE coupon_history_id IN "
                    + "(SELECT id FROM coupon_history WHERE coupon_id = ?)", couponId);
            jdbc.update("DELETE FROM coupon_history WHERE coupon_id = ?", couponId);
            jdbc.update("DELETE FROM coupon WHERE id = ?", couponId);
        }
        if (originalBalance == null) jdbc.update("DELETE FROM wallet WHERE user_id = ?", userId);
        else jdbc.update("UPDATE wallet SET balance = ? WHERE user_id = ?", originalBalance, userId);
    }

    // ---------- 주문서 ----------

    @Test
    @DisplayName("대상 상품이 있는 내 쿠폰만 예상 할인과 함께 보여주고, 최소 금액 미달이면 쓸 수 없다고 알려준다")
    void 고를_수_있는_쿠폰() {
        Long snackCoupon = issue(userId, SNACK);
        Long drinkCoupon = issue(userId, DRINK);
        Long special = issue(userId, null);
        Long meatCoupon = issue(userId, MEAT);
        Long others = issue(otherUserId, SNACK);
        Long orderId = order(atLeast(snack, 6_000), atLeast(snack2, 6_000), one(drink));

        List<OrderCouponResponse> coupons = orderCouponService.getCoupons(userId, orderId).coupons();

        OrderCouponResponse snackResponse = find(coupons, snackCoupon);
        assertThat(snackResponse.targetAmount()).isGreaterThanOrEqualTo(12_000); // 두 상품의 합계로 판정한다
        assertThat(snackResponse.applicable()).isTrue();
        assertThat(snackResponse.expectedDiscountAmount()).isEqualTo(3_000);
        OrderCouponResponse drinkResponse = find(coupons, drinkCoupon);
        assertThat(drinkResponse.applicable()).isFalse();
        assertThat(drinkResponse.expectedDiscountAmount()).isZero();
        assertThat(find(coupons, special).applicable()).isFalse(); // 3만원 미만
        assertThat(coupons).extracting(OrderCouponResponse::couponHistoryId).doesNotContain(meatCoupon, others);
    }

    @Test
    @DisplayName("카테고리마다 한 장씩 쓰고, 상품별로 나눈 할인의 합이 주문 할인과 같다")
    void 여러_장_적용() {
        Long snackCoupon = issue(userId, SNACK);
        Long drinkCoupon = issue(userId, DRINK);
        Long orderId = order(atLeast(snack, 6_000), atLeast(snack2, 7_000), atLeast(drink, 10_000));

        OrderResponse applied = apply(orderId, snackCoupon, drinkCoupon);

        assertThat(applied.discountAmount()).isEqualTo(6_000);
        assertThat(applied.totalAmount()).isEqualTo(applied.itemsAmount() - 6_000 + applied.shippingAmount());
        assertThat(applied.items()).filteredOn(i -> snackCoupon.equals(i.couponHistoryId()))
                .hasSize(2).allMatch(i -> i.discountAmount() > 0)
                .extracting(OrderItemResponse::discountAmount).satisfies(d -> assertThat(d.stream().mapToInt(x -> x).sum()).isEqualTo(3_000));
        assertThat(find(orderCouponService.getCoupons(userId, orderId).coupons(), snackCoupon).applied()).isTrue();
        assertThat(usedOrderId(snackCoupon)).isNull(); // 결제 전에는 사용 처리하지 않는다

        OrderResponse cleared = apply(orderId);
        assertThat(cleared.discountAmount()).isZero();
        assertThat(cleared.totalAmount()).isEqualTo(cleared.itemsAmount() + cleared.shippingAmount());
        assertThat(cleared.items()).extracting(OrderItemResponse::couponHistoryId).containsOnlyNulls();
    }

    @Test
    @DisplayName("특별 쿠폰은 전체 상품 3만원 이상이면 5천원을 깎고, 다른 쿠폰과 함께 쓸 수 없다")
    void 특별_쿠폰() {
        Long special = issue(userId, null);
        Long snackCoupon = issue(userId, SNACK);
        Long orderId = order(atLeast(snack, 15_000), atLeast(drink, 15_000));

        OrderResponse applied = apply(orderId, special);

        assertThat(applied.discountAmount()).isEqualTo(5_000);
        assertThat(applied.items().stream().mapToInt(OrderItemResponse::discountAmount).sum()).isEqualTo(5_000);
        assertFails(OrderErrorCode._ORDER_COUPON_OVERLAP, () -> apply(orderId, special, snackCoupon));
        assertFails(OrderErrorCode._ORDER_COUPON_OVERLAP, () -> apply(orderId, snackCoupon, special));
    }

    @Test
    @DisplayName("잘못된 적용은 거절하고 기존 쿠폰과 금액을 그대로 둔다")
    void 적용_거절() {
        Long snackCoupon = issue(userId, SNACK);
        Long snackCoupon2 = issue(userId, SNACK);
        Long drinkCoupon = issue(userId, DRINK);
        Long meatCoupon = issue(userId, MEAT);
        Long others = issue(otherUserId, SNACK);
        Long expired = issue(userId, SNACK);
        jdbc.update("UPDATE coupon_history SET expires_at = ? WHERE id = ?", LocalDateTime.now().minusMinutes(1), expired);
        Long orderId = order(atLeast(snack, 10_000), one(drink));
        int total = apply(orderId, snackCoupon).totalAmount();

        assertFails(CouponErrorCode._COUPON_NOT_APPLICABLE, () -> apply(orderId, meatCoupon));
        assertFails(CouponErrorCode._COUPON_MIN_AMOUNT_NOT_MET, () -> apply(orderId, drinkCoupon));
        assertFails(OrderErrorCode._ORDER_DUPLICATE_COUPON, () -> apply(orderId, snackCoupon, snackCoupon));
        assertFails(OrderErrorCode._ORDER_COUPON_OVERLAP, () -> apply(orderId, snackCoupon, snackCoupon2));
        assertFails(CouponErrorCode._COUPON_NOT_FOUND, () -> apply(orderId, others));
        assertFails(CouponErrorCode._COUPON_USAGE_EXPIRED, () -> apply(orderId, expired));
        assertFails(OrderErrorCode._ORDER_NOT_FOUND, () -> orderCouponService.getCoupons(otherUserId, orderId));

        OrderResponse order = orderService.getOrder(userId, orderId);
        assertThat(order.totalAmount()).isEqualTo(total);
        assertThat(order.items()).filteredOn(i -> i.productId().equals(snack))
                .extracting(OrderItemResponse::couponHistoryId).containsExactly(snackCoupon);
    }

    // ---------- 잔액 결제 ----------

    @Test
    @DisplayName("할인된 금액만 빠지고 쿠폰은 사용됨, 취소하면 돈과 쿠폰이 모두 돌아온다")
    void 잔액_결제와_취소() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        int total = apply(orderId, coupon).totalAmount();

        payWithWallet(orderId);
        assertThat(balance()).isEqualTo(BALANCE - total);
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);
        Long nextOrderId = order();
        assertFails(CouponErrorCode._COUPON_ALREADY_USED, () -> apply(nextOrderId, coupon));

        orderCancelService.cancel(userId, orderId);
        assertThat(balance()).isEqualTo(BALANCE);
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("같은 쿠폰을 고른 주문 여러 건을 동시에 결제해도 한 건만 성공하고 한 번만 빠진다")
    void 동시_결제() throws Exception {
        Long coupon = issue(userId, SNACK);
        List<Long> orderIds = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < 5; i++) {
            Long orderId = order();
            total = apply(orderId, coupon).totalAmount();
            orderIds.add(orderId);
        }

        CountDownLatch start = new CountDownLatch(1);
        List<BaseCode> failures = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(orderIds.size())) {
            List<Future<BaseCode>> results = orderIds.stream().map(orderId -> pool.submit(() -> {
                start.await();
                try {
                    payWithWallet(orderId);
                    return null;
                } catch (GeneralException e) {
                    return e.getCode();
                }
            })).toList();
            start.countDown();
            for (Future<BaseCode> result : results) if (result.get() != null) failures.add(result.get());
        }

        assertThat(failures).hasSize(4).containsOnly(CouponErrorCode._COUPON_ALREADY_USED);
        assertThat(balance()).isEqualTo(BALANCE - total);
        assertThat(jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, usedOrderId(coupon)))
                .isEqualTo("PAID");
    }

    // ---------- 토스 결제 ----------

    @Test
    @DisplayName("결제창을 두 번 열어도 하나가 끝났다고 쿠폰을 풀지 않는다. 둘 다 끝나야 풀린다")
    void 결제창_두_번() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        apply(orderId, coupon);
        startToss(orderId);
        startToss(orderId);
        List<PgPaymentRow> attempts = orderPaymentMapper.findInFlightPgPaymentsByOrderId(orderId);
        assertThat(attempts).hasSize(2);

        paymentService.reconcilePg(attempts.get(0));
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);

        paymentService.reconcilePg(attempts.get(1));
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("토스 결제 중에는 쿠폰을 바꿀 수 없고, 주문을 취소하면 쿠폰이 돌아온다")
    void 결제_중_쿠폰_변경() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        apply(orderId, coupon);
        startToss(orderId);

        assertFails(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS, () -> apply(orderId));

        orderCancelService.cancel(userId, orderId);
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("토스에 할인된 금액을 보내고, 남은 시도가 만료돼도 결제된 주문의 쿠폰은 유지된다. 환불하면 돌아온다")
    void 토스_승인과_환불() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        int total = apply(orderId, coupon).totalAmount();
        startToss(orderId);
        startToss(orderId);
        PgPaymentRow leftover = orderPaymentMapper.findInFlightPgPaymentsByOrderId(orderId).getFirst();
        String paymentKey = "test_key_" + UUID.randomUUID();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willAnswer(inv ->
                toss(paymentKey, inv.getArgument(1), "DONE", inv.getArgument(2)));
        given(tossClient.cancel(anyString(), anyString(), anyString())).willAnswer(inv ->
                toss(paymentKey, inv.getArgument(1), "CANCELED", total));

        assertThat(paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, total)).amount())
                .isEqualTo(total);
        paymentService.reconcilePg(leftover);
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);

        orderCancelService.cancel(userId, orderId);
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("취소가 503 으로 끝나도 대사가 확정하면 쿠폰이 돌아온다")
    void 대사가_취소를_확정하면_쿠폰도_돌아온다() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        int total = apply(orderId, coupon).totalAmount();
        String paymentKey = approve(orderId, total);
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);

        // 사용자 취소가 토스 5xx 로 끝난다 — 처리권만 잡고 CANCELING 으로 남는다
        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(new TossError("FAILED_REFUND_PROCESS", "일시 오류"), 500));
        assertFails(PaymentErrorCode._PG_UNAVAILABLE, () -> orderCancelService.cancel(userId, orderId));
        assertThat(pgStatus(orderId)).isEqualTo("CANCELING");
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);   // 아직 돌아오면 안 된다

        // 대사가 물어보니 토스는 취소돼 있었다 (응답만 유실됐다)
        given(tossClient.findByPaymentKey(paymentKey))
                .willReturn(Optional.of(toss(paymentKey, pgOrderId(orderId), "CANCELED", total)));

        assertThat(paymentService.reconcilePg(forReconcile(orderId))).isEqualTo(ReconcileOutcome.APPLIED);
        assertThat(usedOrderId(coupon)).isNull();
        assertThat(orderStatus(orderId)).isEqualTo("CANCELED");
    }

    @Test
    @DisplayName("토스가 아직 결제 상태면 대사가 승인으로 되돌리고 쿠폰은 쓴 채로 남는다")
    void 취소가_반영되지_않으면_쿠폰도_그대로() {
        Long coupon = issue(userId, SNACK);
        Long orderId = order();
        int total = apply(orderId, coupon).totalAmount();
        String paymentKey = approve(orderId, total);

        given(tossClient.cancel(anyString(), anyString(), anyString()))
                .willThrow(new TossApiException(null, null));            // 타임아웃
        assertFails(PaymentErrorCode._PG_UNAVAILABLE, () -> orderCancelService.cancel(userId, orderId));

        // 토스는 취소를 받지 못했다 — 취소가 반영되지 않은 것이 확정이다
        given(tossClient.findByPaymentKey(paymentKey))
                .willReturn(Optional.of(toss(paymentKey, pgOrderId(orderId), "DONE", total)));

        assertThat(paymentService.reconcilePg(forReconcile(orderId))).isEqualTo(ReconcileOutcome.FAILED);
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);   // 돈을 안 돌려줬으니 쿠폰도 그대로다
        assertThat(orderStatus(orderId)).isEqualTo("PAID");
        assertThat(pgStatus(orderId)).isEqualTo("APPROVED");

        // APPROVED 로 돌아왔으므로 다시 취소할 수 있다 — 그게 원복의 목적이다
        // 이미 예외를 던지도록 스텁돼 있어 given(mock.cancel(...)) 형태를 쓰면 스텁하는 순간 터진다
        willAnswer(inv -> toss(paymentKey, inv.getArgument(1), "CANCELED", total))
                .given(tossClient).cancel(anyString(), anyString(), anyString());
        orderCancelService.cancel(userId, orderId);
        assertThat(orderStatus(orderId)).isEqualTo("CANCELED");
        assertThat(usedOrderId(coupon)).isNull();
    }

    // ---------- 도우미 ----------

    /** 토스 결제를 승인까지 끝낸다. 돌려주는 값은 그 결제의 paymentKey */
    private String approve(Long orderId, int total) {
        startToss(orderId);
        String paymentKey = "test_key_" + UUID.randomUUID();
        given(tossClient.confirm(anyString(), anyString(), anyInt())).willAnswer(inv ->
                toss(paymentKey, inv.getArgument(1), "DONE", inv.getArgument(2)));
        paymentService.confirmPg(userId, orderId, new ChargeConfirmRequest(paymentKey, total));
        return paymentKey;
    }

    /** 대사가 보는 행. 승인된 뒤에는 findInFlight 로 안 잡힌다 */
    private PgPaymentRow forReconcile(Long orderId) {
        Long pgTransactionId = jdbc.queryForObject("""
                SELECT t.id FROM pg_transaction t JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", Long.class, orderId);
        return paymentService.findPgPaymentForReconcile(pgTransactionId).orElseThrow();
    }

    private String pgOrderId(Long orderId) {
        return jdbc.queryForObject("""
                SELECT t.pg_order_id FROM pg_transaction t JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String pgStatus(Long orderId) {
        return jdbc.queryForObject("""
                SELECT t.status FROM pg_transaction t JOIN order_payment p ON p.pg_transaction_id = t.id
                 WHERE p.order_id = ? ORDER BY p.id DESC LIMIT 1""", String.class, orderId);
    }

    private String orderStatus(Long orderId) {
        return jdbc.queryForObject("SELECT status FROM orders WHERE id = ?", String.class, orderId);
    }


    /** 실제 쿠폰과 같은 조건: 카테고리 1만원 이상 3천원, 전체 3만원 이상 5천원 */
    private Long issue(Long owner, Long categoryId) {
        String name = "test-" + UUID.randomUUID();
        jdbc.update("INSERT INTO coupon (name, category_id, total_quantity, issued_quantity, opens_at, closes_at, "
                        + "discount_type, discount_value, min_order_amount) VALUES (?, ?, 1, 1, ?, ?, 'FIXED', ?, ?)",
                name, categoryId, LocalDateTime.now().minusDays(400).plusNanos(System.nanoTime() % 1_000_000_000_000L),
                LocalDateTime.now().minusDays(1), categoryId == null ? 5_000 : 3_000, categoryId == null ? 30_000 : 10_000);
        Long couponId = jdbc.queryForObject("SELECT id FROM coupon WHERE name = ?", Long.class, name);
        couponIds.add(couponId);
        jdbc.update("INSERT INTO coupon_history (coupon_id, user_id, issued_at, expires_at) VALUES (?, ?, ?, ?)",
                couponId, owner, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(6));
        return jdbc.queryForObject("SELECT id FROM coupon_history WHERE coupon_id = ?", Long.class, couponId);
    }

    /** 1개로는 1만원이 안 되는 상품 */
    private List<Long> productsOf(Long topCategoryId) {
        return jdbc.queryForList("SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id "
                + "JOIN category c ON c.id = p.category_id WHERE c.parent_id = ? AND s.quantity >= 60 "
                + "AND p.price BETWEEN 2000 AND 8000 ORDER BY p.id LIMIT 2", Long.class, topCategoryId);
    }

    /** 판매가 기준으로 amount 원 이상이 되는 가장 적은 수량 */
    private OrderItemRequest atLeast(Long productId, int amount) {
        int price = jdbc.queryForObject("SELECT COALESCE(d.discounted_price, p.price) FROM product p "
                + "LEFT JOIN product_discount d ON d.product_id = p.id WHERE p.id = ?", Integer.class, productId);
        return new OrderItemRequest(productId, (amount + price - 1) / price);
    }

    private static OrderItemRequest one(Long productId) {
        return new OrderItemRequest(productId, 1);
    }

    private Long order(OrderItemRequest... items) {
        return orderService.create(userId, new OrderCreateRequest(List.of(items))).orderId();
    }

    /** 과자 쿠폰을 쓸 수 있는 주문 */
    private Long order() {
        return order(atLeast(snack, 10_000), one(drink));
    }

    private OrderResponse apply(Long orderId, Long... couponHistoryIds) {
        return orderCouponService.apply(userId, orderId, new OrderCouponApplyRequest(Arrays.asList(couponHistoryIds)));
    }

    private static OrderCouponResponse find(List<OrderCouponResponse> coupons, Long couponHistoryId) {
        return coupons.stream().filter(c -> c.couponHistoryId().equals(couponHistoryId)).findFirst().orElseThrow();
    }

    private void payWithWallet(Long orderId) {
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.WALLET, null));
    }

    private void startToss(Long orderId) {
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));
    }

    private static TossPaymentResponse toss(String paymentKey, String pgOrderId, String status, int amount) {
        return new TossPaymentResponse(paymentKey, pgOrderId, status, amount, amount, "KRW",
                OffsetDateTime.parse("2026-12-15T12:00:00+09:00"), "카드", null, "{}");
    }

    private Long usedOrderId(Long couponHistoryId) {
        return jdbc.queryForObject("SELECT used_order_id FROM coupon_history WHERE id = ?", Long.class, couponHistoryId);
    }

    private int balance() {
        return jdbc.queryForObject("SELECT balance FROM wallet WHERE user_id = ?", Integer.class, userId);
    }

    private static void assertFails(BaseCode expected, ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(expected);
    }
}
