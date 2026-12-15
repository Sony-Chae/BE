package com.sonchae.coupon.controller.dto.response;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.domain.Coupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "오늘의 회차 쿠폰. 시각은 모두 한국 시간(KST)")
public record TodayCouponResponse(
        @Schema(description = "쿠폰 id", example = "26") Long couponId,
        @Schema(description = "쿠폰 이름", example = "12시 과자·간식 할인 쿠폰") String name,
        @Schema(description = "적용 대상 대분류 id", example = "1") Long categoryId,
        @Schema(description = "적용 대상 대분류 이름", example = "과자·간식") String categoryName,
        @Schema(description = "SCHEDULED(오픈 전) | OPEN(발급 중) | SOLD_OUT(소진) | CLOSED(발급 마감)", example = "OPEN")
        CouponStatus status,
        @Schema(description = "발급 시작 시각", example = "2026-12-15T12:00:00") LocalDateTime opensAt,
        @Schema(description = "발급 마감 시각", example = "2026-12-15T14:00:00") LocalDateTime closesAt,
        @Schema(description = "오픈까지 남은 초 (서버 시각 기준). 이미 열렸으면 0", example = "0") long secondsUntilOpen,
        @Schema(description = "발급 마감까지 남은 초 (서버 시각 기준). 이미 마감됐으면 0", example = "3600") long secondsUntilClose,
        @Schema(description = "총 발급 수량", example = "100") int totalQuantity,
        @Schema(description = "남은 수량", example = "37") int remainingQuantity,
        @Schema(description = "할인율 (%)", example = "15") int discountRate,
        @Schema(description = "최대 할인 금액 (원). null 이면 상한 없음", example = "5000") Long maxDiscountAmount,
        @Schema(description = "내가 받았는지. 로그인하지 않았거나 토큰이 만료됐으면 null", example = "false", nullable = true)
        Boolean issued
) {
    public static TodayCouponResponse of(Coupon coupon, String categoryName, Boolean issued, LocalDateTime now) {
        return new TodayCouponResponse(
                coupon.getId(), coupon.getName(), coupon.getCategoryId(), categoryName, coupon.status(now),
                coupon.getOpensAt(), coupon.getClosesAt(),
                CouponResponse.secondsUntil(coupon.getOpensAt(), now),
                CouponResponse.secondsUntil(coupon.getClosesAt(), now),
                coupon.getTotalQuantity(), coupon.remainingQuantity(),
                coupon.getDiscountValue().intValue(), coupon.getMaxDiscountAmount(), issued);
    }
}
