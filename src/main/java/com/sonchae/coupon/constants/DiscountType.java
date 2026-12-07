package com.sonchae.coupon.constants;

/** 쿠폰 할인 방식. coupon.discount_type ENUM 과 이름이 같다. */
public enum DiscountType {
    /** 정액 할인 (원). discount_value 는 정수 */
    FIXED,
    /** 정률 할인 (%). discount_value 는 0 초과 100 이하, max_discount_amount 로 상한을 둘 수 있다 */
    PERCENTAGE
}
