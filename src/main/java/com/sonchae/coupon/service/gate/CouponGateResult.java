package com.sonchae.coupon.service.gate;

/** redis/coupon-enter.lua 의 반환값. 이름을 바꾸면 스크립트도 같이 바꾼다. */
public enum CouponGateResult {
    ENTERED,
    NOT_LOADED,
    NOT_OPEN,
    EXPIRED,
    ALREADY_ISSUED,
    SOLD_OUT
}
