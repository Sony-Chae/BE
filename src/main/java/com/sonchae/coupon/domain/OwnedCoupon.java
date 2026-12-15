package com.sonchae.coupon.domain;

import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * 회원이 받은 쿠폰 1장과 할인 규칙 (coupon_history + coupon). 주문 상품 하나에 적용한다.
 *
 * @param categoryId        적용 대상 대분류. null 이면 전체 상품
 * @param maxDiscountAmount 최대 할인 금액 (원). null 이면 상한 없음
 * @param used              이미 결제에 쓰였는지
 */
public record OwnedCoupon(
        Long couponHistoryId,
        Long couponId,
        String name,
        Long categoryId,
        DiscountType discountType,
        BigDecimal discountValue,
        Long maxDiscountAmount,
        LocalDateTime expiresAt,
        boolean used
) {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public boolean appliesTo(Long topCategoryId) {
        return categoryId == null || categoryId.equals(topCategoryId);
    }

    /** 이 상품에 쓸 수 없으면 사유별 예외 (사용됨·기한 지남 409, 대상 카테고리 아님 400) */
    public void validateApplicable(Long topCategoryId, LocalDateTime now) {
        if (used)
            throw new GeneralException(CouponErrorCode._COUPON_ALREADY_USED);

        if (!expiresAt.isAfter(now))
            throw new GeneralException(CouponErrorCode._COUPON_USAGE_EXPIRED);

        if (!appliesTo(topCategoryId))
            throw new GeneralException(CouponErrorCode._COUPON_NOT_APPLICABLE);
    }

    /** 할인 금액 (원 미만 버림). 최대 할인 금액과 상품 금액을 넘지 않는다 */
    public int discountFor(int lineAmount) {
        BigDecimal discount = discountType == DiscountType.PERCENTAGE
                ? BigDecimal.valueOf(lineAmount).multiply(discountValue).divide(HUNDRED, 0, RoundingMode.DOWN)
                : discountValue;
        if (maxDiscountAmount != null) discount = discount.min(BigDecimal.valueOf(maxDiscountAmount));
        return discount.min(BigDecimal.valueOf(lineAmount)).intValue();
    }
}
