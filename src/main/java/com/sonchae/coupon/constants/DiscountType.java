package com.sonchae.coupon.constants;

/** 쿠폰 할인 방식. coupon.discount_type ENUM 과 이름이 같다. 지금 쿠폰은 모두 FIXED 다. */
public enum DiscountType {
    /** 정액 할인 (원). discount_value 는 정수 */
    FIXED,
    /** 정률 할인 (%). 지금은 쓰지 않는다 */
    PERCENTAGE
}
