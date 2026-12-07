package com.sonchae.coupon.constants;

/**
 * 쿠폰 상태. DB 에 저장하지 않고 현재 시각과 수량으로 계산한다 (Coupon.status).
 * 판정 우선순위: EXPIRED → SCHEDULED → SOLD_OUT → OPEN
 */
public enum CouponStatus {
    /** 오픈 전 (now < opens_at). 홈 화면 카운트다운 대상 */
    SCHEDULED,
    /** 발급 중 */
    OPEN,
    /** 오픈했지만 수량 소진 */
    SOLD_OUT,
    /** 만료 (now >= expires_at) */
    EXPIRED
}
