package com.sonchae.order.service;

import com.sonchae.coupon.domain.OwnedCoupon;
import com.sonchae.coupon.service.CouponUsageService;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.response.OrderCouponResponse;
import com.sonchae.order.controller.dto.response.OrderCouponsResponse;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.mapper.OrderMapper;
import com.sonchae.order.mapper.dto.OrderCouponTargetRow;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문서에서 쿠폰 고르기. 쿠폰은 대상 상품(카테고리 또는 전체)의 합계로 최소 금액을 판정한다.
 * 상품 하나에는 쿠폰이 1장만 걸린다. 그래서 카테고리마다 1장씩 쓸 수 있고, 전체 상품 쿠폰은 단독으로만 쓴다.
 *
 * 여기서는 할인 금액만 확정한다. 쿠폰 사용 처리는 결제할 때 한다 (CouponUsageService.use).
 */
@Service
@RequiredArgsConstructor
public class OrderCouponService {

    private final OrderMapper orderMapper;
    private final OrderService orderService;
    private final CouponUsageService couponUsageService;
    private final Clock clock;

    /** 대상 상품이 주문서에 있는 내 쿠폰과 예상 할인 금액. 최소 금액에 못 미치는 쿠폰도 얼마 부족한지 보이게 함께 준다 */
    @Transactional(readOnly = true)
    public OrderCouponsResponse getCoupons(Long userId, Long orderId) {
        validatePayable(userId, orderId);
        List<OrderCouponTargetRow> items = orderMapper.findCouponTargets(orderId);

        List<OrderCouponResponse> coupons = new ArrayList<>();
        for (OwnedCoupon coupon : couponUsageService.getUsableCoupons(userId)) {
            List<OrderCouponTargetRow> targets = targetsOf(coupon, items);
            if (targets.isEmpty()) continue;

            boolean applied = targets.stream().anyMatch(item -> coupon.couponHistoryId().equals(item.couponHistoryId()));
            coupons.add(OrderCouponResponse.of(coupon, amountOf(targets), applied));
        }
        coupons.sort(Comparator.comparingInt(OrderCouponResponse::expectedDiscountAmount).reversed()
                .thenComparing(OrderCouponResponse::expiresAt));
        return OrderCouponsResponse.from(coupons);
    }

    /** 쿠폰을 요청한 목록으로 통째로 바꾸고 주문 금액을 다시 확정한다. 빈 목록이면 모두 뺀다 */
    @Transactional
    public OrderResponse apply(Long userId, Long orderId, OrderCouponApplyRequest request) {
        List<Long> couponHistoryIds = request.couponHistoryIds();
        if (Set.copyOf(couponHistoryIds).size() != couponHistoryIds.size())
            throw new GeneralException(OrderErrorCode._ORDER_DUPLICATE_COUPON);

        // 결제 시작도 같은 행을 잠근다. 결제 금액이 정해진 뒤에 주문 금액이 바뀌는 일을 막는다
        orderService.lockOrder(orderId);
        validatePayable(userId, orderId);
        if (orderMapper.existsReadyPayment(orderId))
            throw new GeneralException(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS);

        List<OrderCouponTargetRow> items = orderMapper.findCouponTargets(orderId);
        LocalDateTime now = LocalDateTime.now(clock);

        orderMapper.clearItemCoupons(orderId);
        Set<Long> couponedProductIds = new HashSet<>();
        int totalDiscount = 0;
        for (Long couponHistoryId : couponHistoryIds) {
            OwnedCoupon coupon = couponUsageService.getOwnedCoupon(userId, couponHistoryId);
            List<OrderCouponTargetRow> targets = targetsOf(coupon, items);
            if (targets.isEmpty())
                throw new GeneralException(CouponErrorCode._COUPON_NOT_APPLICABLE);

            int targetAmount = amountOf(targets);
            coupon.validateUsable(targetAmount, now);
            if (!targets.stream().allMatch(item -> couponedProductIds.add(item.productId())))
                throw new GeneralException(OrderErrorCode._ORDER_COUPON_OVERLAP);

            int discount = coupon.discountFor(targetAmount);
            allocate(orderId, couponHistoryId, targets, targetAmount, discount);
            totalDiscount += discount;
        }
        orderMapper.updateDiscount(orderId, totalDiscount);

        return orderService.getOrder(userId, orderId);
    }

    /**
     * 할인 금액을 대상 상품에 금액 비율로 나눠 적는다.
     * 누적 금액으로 계산해 앞 상품까지의 몫을 빼므로, 버림 오차 없이 합이 할인 금액과 정확히 같다.
     */
    private void allocate(Long orderId, Long couponHistoryId, List<OrderCouponTargetRow> targets,
                          int targetAmount, int discount) {
        long accumulatedAmount = 0;
        int allocated = 0;
        for (OrderCouponTargetRow item : targets) {
            accumulatedAmount += item.lineAmount();
            int allocatedSoFar = (int) (discount * accumulatedAmount / targetAmount);
            orderMapper.updateItemCoupon(orderId, item.productId(), couponHistoryId, allocatedSoFar - allocated);
            allocated = allocatedSoFar;
        }
    }

    private static List<OrderCouponTargetRow> targetsOf(OwnedCoupon coupon, List<OrderCouponTargetRow> items) {
        return items.stream().filter(item -> coupon.appliesTo(item.topCategoryId())).toList();
    }

    private static int amountOf(List<OrderCouponTargetRow> items) {
        return items.stream().mapToInt(OrderCouponTargetRow::lineAmount).sum();
    }

    /** 내 주문이 아니면 404, 결제·취소·만료된 주문서면 409 */
    private void validatePayable(Long userId, Long orderId) {
        if (!orderService.getOrderRow(userId, orderId).payable())
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE);
    }
}
