package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;

@Schema(description = "선착순 쿠폰. 시각은 모두 한국 시간(KST)")
public record CouponResponse(
        @Schema(description = "쿠폰 id", example = "2") Long couponId,
        @Schema(description = "쿠폰 이름", example = "12시 선착순 3,000원 할인") String name,
        @Schema(description = "SCHEDULED(오픈 전) | OPEN(발급 중) | SOLD_OUT(소진) | EXPIRED(만료)", example = "SCHEDULED")
        CouponStatus status,
        @Schema(description = "발급 시작 시각", example = "2026-12-08T12:00:00") LocalDateTime opensAt,
        @Schema(description = "만료 시각. 시드 쿠폰만 null", example = "2026-12-15T23:59:59") LocalDateTime expiresAt,
        @Schema(description = "오픈까지 남은 초 (서버 시각 기준). 이미 열렸으면 0. "
                + "기기 시계가 틀려도 카운트다운이 맞도록 이 값으로 계산한다", example = "3600")
        long secondsUntilOpen,
        @Schema(description = "총 발급 수량", example = "100") int totalQuantity,
        @Schema(description = "남은 수량", example = "100") int remainingQuantity,
        @Schema(description = "FIXED(정액) | PERCENTAGE(정률). 시드 쿠폰만 null", example = "FIXED") DiscountType discountType,
        @Schema(description = "할인 값 (원 또는 %)", example = "3000") BigDecimal discountValue,
        @Schema(description = "최소 주문 금액 (원)", example = "15000") Long minOrderAmount,
        @Schema(description = "최대 할인 금액 (원). 정률 쿠폰만", example = "null") Long maxDiscountAmount
) {
    public static CouponResponse of(Coupon coupon, LocalDateTime now) {
        return new CouponResponse(
                coupon.getId(), coupon.getName(), coupon.status(now),
                coupon.getOpensAt(), coupon.getExpiresAt(), secondsUntilOpen(coupon.getOpensAt(), now),
                coupon.getTotalQuantity(), coupon.remainingQuantity(),
                coupon.getDiscountType(), coupon.getDiscountValue(),
                coupon.getMinOrderAmount(), coupon.getMaxDiscountAmount());
    }

    /** 올림 — 0.3초 남았는데 0 을 주면 화면은 "오픈" 인데 발급은 거절되는 순간이 생긴다 */
    static long secondsUntilOpen(LocalDateTime opensAt, LocalDateTime now) {
        if (!now.isBefore(opensAt)) return 0;
        Duration remaining = Duration.between(now, opensAt);
        return remaining.toSeconds() + (remaining.toNanosPart() > 0 ? 1 : 0);
    }
}
