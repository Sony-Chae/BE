package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemCouponRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.controller.dto.response.ApplicableCouponResponse;
import com.sonchae.order.controller.dto.response.OrderItemCouponsResponse;
import com.sonchae.order.controller.dto.response.OrderItemResponse;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.service.OrderCouponService;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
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
    private Long drink;
    private Integer originalBalance;
    private final List<Long> couponIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        List<Long> users = jdbc.queryForList("SELECT id FROM users ORDER BY id LIMIT 2", Long.class);
        userId = users.get(0);
        otherUserId = users.get(1);
        snack = productOf(SNACK);
        drink = productOf(DRINK);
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
    @DisplayName("상품마다 대상 카테고리 쿠폰만, 예상 할인 금액과 함께 보여준다")
    void 쓸_수_있는_쿠폰() {
        Long snackCoupon = issue(userId, SNACK, 15, 5_000L);
        Long special = issue(userId, null, 30, null);
        issue(otherUserId, SNACK, 15, 5_000L);
        Long orderId = order(2);

        List<OrderItemCouponsResponse> items = orderCouponService.getCoupons(userId, orderId).items();
        OrderItemCouponsResponse snackItem = items.stream().filter(i -> i.productId().equals(snack)).findFirst().orElseThrow();
        OrderItemCouponsResponse drinkItem = items.stream().filter(i -> i.productId().equals(drink)).findFirst().orElseThrow();

        assertThat(couponOf(snackItem, snackCoupon).expectedDiscountAmount())
                .isEqualTo(Math.min(snackItem.lineAmount() * 15 / 100, 5_000));
        assertThat(couponOf(snackItem, special).expectedDiscountAmount()).isEqualTo(snackItem.lineAmount() * 30 / 100);
        assertThat(drinkItem.coupons()).extracting(ApplicableCouponResponse::couponHistoryId)
                .contains(special).doesNotContain(snackCoupon);
    }

    @Test
    @DisplayName("상품마다 한 장씩 여러 장을 쓰고, 상품별 할인의 합이 주문 할인과 같다. 예상 금액 그대로 적용된다")
    void 여러_장_적용() {
        Long snackCoupon = issue(userId, SNACK, 15, 5_000L);
        Long drinkCoupon = issue(userId, DRINK, 15, 5_000L);
        Long orderId = order(2);
        int expected = orderCouponService.getCoupons(userId, orderId).items().stream()
                .mapToInt(i -> couponOf(i, i.productId().equals(snack) ? snackCoupon : drinkCoupon).expectedDiscountAmount())
                .sum();

        OrderResponse applied = apply(orderId, use(snack, snackCoupon), use(drink, drinkCoupon));

        assertThat(applied.discountAmount()).isEqualTo(expected).isPositive();
        assertThat(applied.items().stream().mapToInt(OrderItemResponse::discountAmount).sum()).isEqualTo(expected);
        assertThat(applied.totalAmount()).isEqualTo(applied.itemsAmount() - expected + applied.shippingAmount());
        assertThat(usedOrderId(snackCoupon)).isNull(); // 결제 전에는 사용 처리하지 않는다

        OrderResponse cleared = apply(orderId);
        assertThat(cleared.discountAmount()).isZero();
        assertThat(cleared.totalAmount()).isEqualTo(cleared.itemsAmount() + cleared.shippingAmount());
        assertThat(cleared.items()).extracting(OrderItemResponse::couponHistoryId).containsOnlyNulls();
    }

    @Test
    @DisplayName("두 상품의 쿠폰을 맞바꿀 수 있다")
    void 쿠폰_맞바꾸기() {
        Long first = issue(userId, null, 30, null);
        Long second = issue(userId, null, 30, null);
        Long orderId = order(1);

        apply(orderId, use(snack, first), use(drink, second));
        OrderResponse swapped = apply(orderId, use(snack, second), use(drink, first));

        assertThat(swapped.items()).filteredOn(i -> i.productId().equals(snack))
                .extracting(OrderItemResponse::couponHistoryId).containsExactly(second);
    }

    @Test
    @DisplayName("잘못된 적용은 거절하고 기존 쿠폰과 금액을 그대로 둔다")
    void 적용_거절() {
        Long snackCoupon = issue(userId, SNACK, 15, 5_000L);
        Long special = issue(userId, null, 30, null);
        Long others = issue(otherUserId, null, 30, null);
        Long expired = issue(userId, null, 30, null);
        jdbc.update("UPDATE coupon_history SET expires_at = ? WHERE id = ?", LocalDateTime.now().minusMinutes(1), expired);
        Long orderId = order(1);
        int total = apply(orderId, use(snack, snackCoupon)).totalAmount();

        assertFails(CouponErrorCode._COUPON_NOT_APPLICABLE, () -> apply(orderId, use(drink, snackCoupon)));
        assertFails(OrderErrorCode._ORDER_DUPLICATE_COUPON, () -> apply(orderId, use(snack, special), use(drink, special)));
        assertFails(OrderErrorCode._ORDER_DUPLICATE_ITEM_COUPON, () -> apply(orderId, use(snack, special), use(snack, snackCoupon)));
        assertFails(CouponErrorCode._COUPON_NOT_FOUND, () -> apply(orderId, use(snack, others)));
        assertFails(CouponErrorCode._COUPON_USAGE_EXPIRED, () -> apply(orderId, use(snack, expired)));
        assertFails(OrderErrorCode._ORDER_ITEM_NOT_FOUND, () -> apply(orderId, use(-1L, special)));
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
        Long coupon = issue(userId, SNACK, 15, 5_000L);
        Long orderId = order(1);
        int total = apply(orderId, use(snack, coupon)).totalAmount();

        payWithWallet(orderId);
        assertThat(balance()).isEqualTo(BALANCE - total);
        assertThat(usedOrderId(coupon)).isEqualTo(orderId);
        Long nextOrderId = order(1);
        assertFails(CouponErrorCode._COUPON_ALREADY_USED, () -> apply(nextOrderId, use(snack, coupon)));

        orderCancelService.cancel(userId, orderId);
        assertThat(balance()).isEqualTo(BALANCE);
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("같은 쿠폰을 고른 주문 여러 건을 동시에 결제해도 한 건만 성공하고 한 번만 빠진다")
    void 동시_결제() throws Exception {
        Long coupon = issue(userId, SNACK, 15, 5_000L);
        List<Long> orderIds = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < 5; i++) {
            Long orderId = order(1);
            total = apply(orderId, use(snack, coupon)).totalAmount();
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
        Long coupon = issue(userId, SNACK, 15, 5_000L);
        Long orderId = order(1);
        apply(orderId, use(snack, coupon));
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
        Long coupon = issue(userId, SNACK, 15, 5_000L);
        Long orderId = order(1);
        apply(orderId, use(snack, coupon));
        startToss(orderId);

        assertFails(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS, () -> apply(orderId));

        orderCancelService.cancel(userId, orderId);
        assertThat(usedOrderId(coupon)).isNull();
    }

    @Test
    @DisplayName("토스에 할인된 금액을 보내고, 남은 시도가 만료돼도 결제된 주문의 쿠폰은 유지된다. 환불하면 돌아온다")
    void 토스_승인과_환불() {
        Long coupon = issue(userId, SNACK, 15, 5_000L);
        Long orderId = order(1);
        int total = apply(orderId, use(snack, coupon)).totalAmount();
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

    // ---------- 도우미 ----------

    private Long issue(Long owner, Long categoryId, int rate, Long maxDiscount) {
        String name = "test-" + UUID.randomUUID();
        jdbc.update("INSERT INTO coupon (name, category_id, total_quantity, issued_quantity, opens_at, closes_at, "
                        + "discount_type, discount_value, max_discount_amount) "
                        + "VALUES (?, ?, 1, 1, ?, ?, 'PERCENTAGE', ?, ?)",
                name, categoryId, LocalDateTime.now().minusDays(400).plusNanos(System.nanoTime() % 1_000_000_000_000L),
                LocalDateTime.now().minusDays(1), rate, maxDiscount);
        Long couponId = jdbc.queryForObject("SELECT id FROM coupon WHERE name = ?", Long.class, name);
        couponIds.add(couponId);
        jdbc.update("INSERT INTO coupon_history (coupon_id, user_id, issued_at, expires_at) VALUES (?, ?, ?, ?)",
                couponId, owner, LocalDateTime.now().minusHours(1), LocalDateTime.now().plusDays(6));
        return jdbc.queryForObject("SELECT id FROM coupon_history WHERE coupon_id = ?", Long.class, couponId);
    }

    private Long productOf(Long topCategoryId) {
        return jdbc.queryForObject("SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id "
                + "JOIN category c ON c.id = p.category_id WHERE c.parent_id = ? AND s.quantity >= 20 "
                + "ORDER BY p.id LIMIT 1", Long.class, topCategoryId);
    }

    private Long order(int quantity) {
        return orderService.create(userId, new OrderCreateRequest(List.of(
                new OrderItemRequest(snack, quantity), new OrderItemRequest(drink, quantity)))).orderId();
    }

    private OrderResponse apply(Long orderId, OrderItemCouponRequest... coupons) {
        return orderCouponService.apply(userId, orderId, new OrderCouponApplyRequest(Arrays.asList(coupons)));
    }

    private static OrderItemCouponRequest use(Long productId, Long couponHistoryId) {
        return new OrderItemCouponRequest(productId, couponHistoryId);
    }

    private static ApplicableCouponResponse couponOf(OrderItemCouponsResponse item, Long couponHistoryId) {
        return item.coupons().stream().filter(c -> c.couponHistoryId().equals(couponHistoryId)).findFirst().orElseThrow();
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
