package com.sonchae.order.controller.dto.response;

import com.sonchae.coupon.domain.OwnedCoupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "이 상품에 쓸 수 있는 내 쿠폰")
public record ApplicableCouponResponse(
        @Schema(description = "쿠폰 발급 id. 적용할 때 이 값을 보낸다", example = "15") Long couponHistoryId,
        @Schema(example = "12시 과자·간식 할인 쿠폰") String name,
        @Schema(description = "할인율 (%)", example = "15") int discountRate,
        @Schema(description = "최대 할인 금액 (원). null 이면 상한 없음", example = "5000") Long maxDiscountAmount,
        @Schema(description = "사용 기한 (KST)", example = "2026-12-22T12:00:01") LocalDateTime expiresAt,
        @Schema(description = "이 상품에 적용했을 때 할인되는 금액 (원)", example = "864") int expectedDiscountAmount
) {
    public static ApplicableCouponResponse of(OwnedCoupon coupon, int lineAmount) {
        return new ApplicableCouponResponse(coupon.couponHistoryId(), coupon.name(), coupon.discountValue().intValue(),
                coupon.maxDiscountAmount(), coupon.expiresAt(), coupon.discountFor(lineAmount));
    }
}
