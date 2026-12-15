package com.sonchae.coupon.domain;

import java.time.Duration;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 쿠폰 발급 1건 (coupon_history 1행). (coupon_id, user_id) 유니크가 1인 1매를 보장한다.
 * 사용 기한은 받은 시각 + 7일이다. 회차(Coupon.closesAt)가 마감돼도 받은 쿠폰은 기한까지 쓸 수 있다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class CouponHistory {

    public static final Duration USAGE_PERIOD = Duration.ofDays(7);

    private Long id;
    private Long couponId;
    private Long userId;
    private LocalDateTime issuedAt;
    private LocalDateTime expiresAt;

    public static CouponHistory create(Long couponId, Long userId, LocalDateTime issuedAt) {
        return CouponHistory.builder()
                .couponId(couponId)
                .userId(userId)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plus(USAGE_PERIOD))
                .build();
    }
}
