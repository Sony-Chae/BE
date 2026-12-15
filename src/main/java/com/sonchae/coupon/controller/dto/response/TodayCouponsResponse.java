package com.sonchae.coupon.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "오늘의 회차 쿠폰 목록")
public record TodayCouponsResponse(
        @Schema(description = "오픈 시각 순. 마감·소진된 회차도 포함한다") List<TodayCouponResponse> coupons
) {
    public static TodayCouponsResponse from(List<TodayCouponResponse> coupons) {
        return new TodayCouponsResponse(coupons);
    }
}
