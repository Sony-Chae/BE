package com.sonchae.order.controller.dto.response;

import com.sonchae.order.mapper.dto.OrderCouponTargetRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "주문 상품과 쓸 수 있는 쿠폰")
public record OrderItemCouponsResponse(
        @Schema(example = "1") Long productId,
        @Schema(example = "서울우유 1L") String productName,
        @Schema(description = "줄 합계 = 적용 단가 × 수량. 쿠폰 할인의 기준", example = "5760") int lineAmount,
        @Schema(description = "지금 적용된 쿠폰 발급 id. 없으면 null", example = "15") Long appliedCouponHistoryId,
        @Schema(description = "쓸 수 있는 쿠폰. 할인 금액이 큰 순") List<ApplicableCouponResponse> coupons
) {
    public static OrderItemCouponsResponse of(OrderCouponTargetRow item, List<ApplicableCouponResponse> coupons) {
        return new OrderItemCouponsResponse(item.productId(), item.productName(), item.lineAmount(),
                item.couponHistoryId(), coupons);
    }
}
