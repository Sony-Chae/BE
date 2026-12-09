package com.sonchae.coupon.domain;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 쿠폰 발급 1건 (coupon_history 1행). (coupon_id, user_id) 유니크가 1인 1매를 보장한다. */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CouponHistory {
    private Long id;
    private Long couponId;
    private Long userId;
    private LocalDateTime issuedAt;

    public static CouponHistory create(Long couponId, Long userId, LocalDateTime now) {
        return CouponHistory.builder().couponId(couponId).userId(userId).issuedAt(now).build();
    }
}
