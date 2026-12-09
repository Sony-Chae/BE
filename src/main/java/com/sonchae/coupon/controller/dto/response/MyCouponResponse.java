package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "내가 받은 쿠폰. 시각은 모두 한국 시간(KST)")
public record MyCouponResponse(
        @Schema(description = "발급 id. 주문에 쿠폰을 적용할 때 쓴다", example = "15") Long couponHistoryId,
        @Schema(description = "쿠폰 id", example = "2") Long couponId,
        @Schema(description = "쿠폰 이름", example = "12시 선착순 30% 할인") String name,
        @Schema(description = "할인율 (%)", example = "30") int discountRate,
        @Schema(description = "받은 시각", example = "2026-12-08T12:00:01") LocalDateTime issuedAt,
        @Schema(description = "만료 시각. 시드 쿠폰만 null", example = "2026-12-15T23:59:59") LocalDateTime expiresAt
) {
    public static MyCouponResponse of(Coupon coupon, CouponHistory history) {
        return new MyCouponResponse(history.getId(), coupon.getId(), coupon.getName(),
                coupon.getDiscountValue().intValue(), history.getIssuedAt(), coupon.getExpiresAt());
    }
}
