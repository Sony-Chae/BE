package com.sonchae.order.controller.dto.response;

import com.sonchae.coupon.domain.OwnedCoupon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "주문서에 대상 상품이 있는 내 쿠폰")
public record OrderCouponResponse(
        @Schema(description = "쿠폰 발급 id. 적용할 때 이 값을 보낸다", example = "15") Long couponHistoryId,
        @Schema(example = "12시 과자·간식 할인 쿠폰") String name,
        @Schema(description = "적용 대상 대분류 id. null 이면 전체 상품", example = "1") Long categoryId,
        @Schema(description = "할인 금액 (원)", example = "3000") int discountAmount,
        @Schema(description = "대상 상품 합계가 이 금액 이상이어야 쓸 수 있다 (원)", example = "10000") int minOrderAmount,
        @Schema(description = "이 주문서의 대상 상품 합계 (원)", example = "12000") int targetAmount,
        @Schema(description = "최소 금액을 채워 쓸 수 있는가. false 면 minOrderAmount - targetAmount 만큼 부족하다", example = "true")
        boolean applicable,
        @Schema(description = "이 쿠폰을 쓰면 할인되는 금액 (원). 쓸 수 없으면 0", example = "3000") int expectedDiscountAmount,
        @Schema(description = "지금 주문서에 적용돼 있는가", example = "false") boolean applied,
        @Schema(description = "사용 기한 (KST)", example = "2026-12-22T12:00:01") LocalDateTime expiresAt
) {
    public static OrderCouponResponse of(OwnedCoupon coupon, int targetAmount, boolean applied) {
        return new OrderCouponResponse(coupon.couponHistoryId(), coupon.name(), coupon.categoryId(),
                coupon.discountAmount(), coupon.minOrderAmount(), targetAmount, coupon.meetsMinimum(targetAmount),
                coupon.discountFor(targetAmount), applied, coupon.expiresAt());
    }
}
