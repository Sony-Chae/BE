package com.sonchae.order.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "주문서에서 고를 수 있는 쿠폰")
public record OrderCouponsResponse(
        @Schema(description = "할인 금액이 큰 순, 같으면 사용 기한이 빠른 순. 최소 금액 미달 쿠폰은 뒤에 나온다")
        List<OrderCouponResponse> coupons
) {
    public static OrderCouponsResponse from(List<OrderCouponResponse> coupons) {
        return new OrderCouponsResponse(coupons);
    }
}
