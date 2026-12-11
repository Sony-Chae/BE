package com.sonchae.coupon.kafka;

import java.time.LocalDateTime;

/**
 * Redis 관문을 통과한 발급 신청. 컨슈머가 이 값으로 발급 이력을 저장한다.
 *
 * @param requestedAt 관문을 통과한 시각. 저장할 때 발급 시각(issued_at)으로 쓴다
 */
public record CouponIssueMessage(Long couponId, Long userId, LocalDateTime requestedAt) {

    public static CouponIssueMessage of(Long couponId, Long userId, LocalDateTime requestedAt) {
        return new CouponIssueMessage(couponId, userId, requestedAt);
    }
}
