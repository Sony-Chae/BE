package com.sonchae.coupon.constants;

/**
 * 쿠폰 상태. DB 에 저장하지 않고 현재 시각과 수량으로 계산한다 (Coupon.status).
 * 판정 우선순위: CLOSED → SCHEDULED → SOLD_OUT → OPEN
 */
public enum CouponStatus {
    /** 오픈 전 (now < opens_at). 홈 화면 카운트다운 대상 */
    SCHEDULED,
    /** 발급 중 */
    OPEN,
    /** 오픈했지만 수량 소진 */
    SOLD_OUT,
    /** 발급 마감 (now >= closes_at). 이미 받은 쿠폰은 각자의 사용 기한까지 쓸 수 있다 */
    CLOSED
}
