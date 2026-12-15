package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Duration;
import java.time.LocalDateTime;

@Schema(description = "선착순 쿠폰. 시각은 모두 한국 시간(KST)")
public record CouponResponse(
        @Schema(description = "쿠폰 id", example = "2") Long couponId,
        @Schema(description = "쿠폰 이름", example = "12시 과자·간식 할인 쿠폰") String name,
        @Schema(description = "적용 대상 대분류 id. null 이면 전체 상품", example = "1") Long categoryId,
        @Schema(description = "SCHEDULED(오픈 전) | OPEN(발급 중) | SOLD_OUT(소진) | CLOSED(발급 마감)", example = "SCHEDULED")
        CouponStatus status,
        @Schema(description = "발급 시작 시각", example = "2026-12-08T12:00:00") LocalDateTime opensAt,
        @Schema(description = "발급 마감 시각. 시드 쿠폰만 null", example = "2026-12-08T14:00:00") LocalDateTime closesAt,
        @Schema(description = "오픈까지 남은 초 (서버 시각 기준). 이미 열렸으면 0. "
                + "기기 시계가 틀려도 카운트다운이 맞도록 이 값으로 계산한다", example = "3600")
        long secondsUntilOpen,
        @Schema(description = "총 발급 수량", example = "100") int totalQuantity,
        @Schema(description = "남은 수량", example = "100") int remainingQuantity,
        @Schema(description = "할인율 (%). 매일 회차 쿠폰 15, 특별 쿠폰 30", example = "15") int discountRate,
        @Schema(description = "최대 할인 금액 (원). null 이면 상한 없음", example = "5000") Long maxDiscountAmount
) {
    public static CouponResponse of(Coupon coupon, LocalDateTime now) {
        return new CouponResponse(
                coupon.getId(), coupon.getName(), coupon.getCategoryId(), coupon.status(now),
                coupon.getOpensAt(), coupon.getClosesAt(), secondsUntilOpen(coupon.getOpensAt(), now),
                coupon.getTotalQuantity(), coupon.remainingQuantity(),
                coupon.getDiscountValue().intValue(), coupon.getMaxDiscountAmount());
    }

    /** 올림 — 0.3초 남았는데 0 을 주면 화면은 "오픈" 인데 발급은 거절되는 순간이 생긴다 */
    static long secondsUntilOpen(LocalDateTime opensAt, LocalDateTime now) {
        if (!now.isBefore(opensAt)) return 0;
        Duration remaining = Duration.between(now, opensAt);
        return remaining.toSeconds() + (remaining.toNanosPart() > 0 ? 1 : 0);
    }
}
