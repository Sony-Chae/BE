package com.sonchae.coupon.mapper.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 내 쿠폰 목록 1행 (coupon_history + coupon + 사용 여부) */
public record MyCouponRow(
        Long couponHistoryId,
        Long couponId,
        String name,
        Long categoryId,
        BigDecimal discountValue,
        Long maxDiscountAmount,
        LocalDateTime issuedAt,
        LocalDateTime expiresAt,
        boolean used
) {
}
