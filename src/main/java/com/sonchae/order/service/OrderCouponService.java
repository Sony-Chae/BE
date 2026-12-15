package com.sonchae.order.service;

import com.sonchae.coupon.domain.OwnedCoupon;
import com.sonchae.coupon.service.CouponUsageService;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.request.OrderItemCouponRequest;
import com.sonchae.order.controller.dto.response.ApplicableCouponResponse;
import com.sonchae.order.controller.dto.response.OrderCouponsResponse;
import com.sonchae.order.controller.dto.response.OrderItemCouponsResponse;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.mapper.OrderMapper;
import com.sonchae.order.mapper.dto.OrderCouponTargetRow;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문서에서 쿠폰 고르기. 상품 하나에 쿠폰 1장, 쿠폰 1장은 상품 하나에만 쓴다 (한 주문에 여러 장 가능).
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

    /** 상품마다 쓸 수 있는 쿠폰과 예상 할인 금액. 할인이 큰 순, 같으면 사용 기한이 빠른 순 */
    @Transactional(readOnly = true)
    public OrderCouponsResponse getCoupons(Long userId, Long orderId) {
        validatePayable(userId, orderId);
        List<OwnedCoupon> coupons = couponUsageService.getUsableCoupons(userId);

        return OrderCouponsResponse.from(orderMapper.findCouponTargets(orderId).stream()
                .map(item -> OrderItemCouponsResponse.of(item, applicableCoupons(item, coupons)))
                .toList());
    }

    /** 쿠폰을 요청한 목록으로 통째로 바꾸고 주문 금액을 다시 확정한다. 빈 목록이면 모두 뺀다 */
    @Transactional
    public OrderResponse apply(Long userId, Long orderId, OrderCouponApplyRequest request) {
        validateNoDuplicates(request.coupons());

        // 결제 시작도 같은 행을 잠근다. 결제 금액이 정해진 뒤에 주문 금액이 바뀌는 일을 막는다
        orderService.lockOrder(orderId);
        validatePayable(userId, orderId);
        if (orderMapper.existsReadyPayment(orderId))
            throw new GeneralException(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS);

        Map<Long, OrderCouponTargetRow> items = orderMapper.findCouponTargets(orderId).stream()
                .collect(Collectors.toMap(OrderCouponTargetRow::productId, Function.identity()));
        LocalDateTime now = LocalDateTime.now(clock);

        orderMapper.clearItemCoupons(orderId); // 먼저 비워야 두 상품의 쿠폰을 맞바꿀 때 유니크 키에 걸리지 않는다
        int totalDiscount = 0;
        for (OrderItemCouponRequest selected : request.coupons()) {
            OrderCouponTargetRow item = items.get(selected.productId());
            if (item == null)
                throw new GeneralException(OrderErrorCode._ORDER_ITEM_NOT_FOUND);

            OwnedCoupon coupon = couponUsageService.getOwnedCoupon(userId, selected.couponHistoryId());
            coupon.validateApplicable(item.topCategoryId(), now);

            int discount = coupon.discountFor(item.lineAmount());
            orderMapper.updateItemCoupon(orderId, item.productId(), coupon.couponHistoryId(), discount);
            totalDiscount += discount;
        }
        orderMapper.updateDiscount(orderId, totalDiscount);

        return orderService.getOrder(userId, orderId);
    }

    /** 내 주문이 아니면 404, 결제·취소·만료된 주문서면 409 */
    private void validatePayable(Long userId, Long orderId) {
        if (!orderService.getOrderRow(userId, orderId).payable())
            throw new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE);
    }

    private static void validateNoDuplicates(List<OrderItemCouponRequest> coupons) {
        if (coupons.stream().map(OrderItemCouponRequest::productId).distinct().count() != coupons.size())
            throw new GeneralException(OrderErrorCode._ORDER_DUPLICATE_ITEM_COUPON);

        if (coupons.stream().map(OrderItemCouponRequest::couponHistoryId).distinct().count() != coupons.size())
            throw new GeneralException(OrderErrorCode._ORDER_DUPLICATE_COUPON);
    }

    private static List<ApplicableCouponResponse> applicableCoupons(OrderCouponTargetRow item, List<OwnedCoupon> coupons) {
        return coupons.stream()
                .filter(coupon -> coupon.appliesTo(item.topCategoryId()))
                .map(coupon -> ApplicableCouponResponse.of(coupon, item.lineAmount()))
                .sorted(Comparator.comparingInt(ApplicableCouponResponse::expectedDiscountAmount).reversed()
                        .thenComparing(ApplicableCouponResponse::expiresAt))
                .toList();
    }
}
