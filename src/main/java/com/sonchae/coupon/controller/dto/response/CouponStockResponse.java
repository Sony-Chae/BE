package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "쿠폰 남은 수량 (폴링용)")
public record CouponStockResponse(
        @Schema(description = "쿠폰 id", example = "26") Long couponId,
        @Schema(description = "SCHEDULED(오픈 전) | OPEN(발급 중) | SOLD_OUT(소진) | CLOSED(발급 마감)", example = "OPEN")
        CouponStatus status,
        @Schema(description = "총 발급 수량", example = "100") int totalQuantity,
        @Schema(description = "남은 수량. 최대 1초 늦을 수 있다", example = "37") int remainingQuantity
) {
    public static CouponStockResponse of(Coupon coupon, LocalDateTime now) {
        return new CouponStockResponse(coupon.getId(), coupon.status(now),
                coupon.getTotalQuantity(), coupon.remainingQuantity());
    }
}
