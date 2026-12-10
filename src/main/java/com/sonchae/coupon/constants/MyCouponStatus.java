package com.sonchae.coupon.constants;

import java.time.LocalDateTime;

/**
 * 내가 받은 쿠폰(발급분)의 상태. DB 에 저장하지 않고 조회할 때 계산한다.
 * 판정 우선순위: USED → EXPIRED → AVAILABLE (이미 쓴 쿠폰은 만료가 지나도 USED)
 */
public enum MyCouponStatus {
    /** 안 쓰였고 만료 전 */
    AVAILABLE,
    /** 주문에 쓰임 (orders.coupon_history_id 가 가리킴). 주문 취소로 NULL 이 되면 다시 AVAILABLE */
    USED,
    /** 안 쓰였고 만료 시각이 지남 */
    EXPIRED;

    public static MyCouponStatus of(boolean used, LocalDateTime expiresAt, LocalDateTime now) {
        if (used) return USED;
        if (expiresAt != null && !expiresAt.isAfter(now)) return EXPIRED;
        return AVAILABLE;
    }
}
