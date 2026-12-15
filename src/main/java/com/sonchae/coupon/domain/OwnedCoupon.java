package com.sonchae.coupon.domain;

import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;

/**
 * 회원이 받은 쿠폰 1장과 할인 규칙 (coupon_history + coupon).
 * 대상 상품(카테고리 또는 전체)의 합계가 최소 금액 이상이면 정해진 금액을 깎는다.
 *
 * @param categoryId     적용 대상 대분류. null 이면 전체 상품
 * @param discountAmount 할인 금액 (원)
 * @param minOrderAmount 대상 상품 합계가 이 금액 이상이어야 쓸 수 있다 (원)
 * @param used           이미 결제에 쓰였는지
 */
public record OwnedCoupon(
        Long couponHistoryId,
        Long couponId,
        String name,
        Long categoryId,
        int discountAmount,
        int minOrderAmount,
        LocalDateTime expiresAt,
        boolean used
) {
    public boolean appliesTo(Long topCategoryId) {
        return categoryId == null || categoryId.equals(topCategoryId);
    }

    public boolean meetsMinimum(int targetAmount) {
        return targetAmount >= minOrderAmount;
    }

    /** 쓸 수 없으면 사유별 예외 (사용됨·기한 지남 409, 최소 금액 미달 400) */
    public void validateUsable(int targetAmount, LocalDateTime now) {
        if (used)
            throw new GeneralException(CouponErrorCode._COUPON_ALREADY_USED);

        if (!expiresAt.isAfter(now))
            throw new GeneralException(CouponErrorCode._COUPON_USAGE_EXPIRED);

        if (!meetsMinimum(targetAmount))
            throw new GeneralException(CouponErrorCode._COUPON_MIN_AMOUNT_NOT_MET);
    }

    /** 대상 상품 합계가 targetAmount 일 때 할인되는 금액. 최소 금액 미달이면 0, 상품 금액을 넘지 않는다 */
    public int discountFor(int targetAmount) {
        return meetsMinimum(targetAmount) ? Math.min(discountAmount, targetAmount) : 0;
    }
}
