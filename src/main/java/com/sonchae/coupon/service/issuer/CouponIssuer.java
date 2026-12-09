package com.sonchae.coupon.service.issuer;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;

/** 선착순 경합 구간(수량 확인 → 차감 → 이력 저장). 동시성 제어 방식마다 구현체를 하나씩 둔다. */
public interface CouponIssuer {

    /**
     * 소진이면 COUPON409-SOLD_OUT, 이미 받았으면 COUPON409-ALREADY_ISSUED.
     *
     * @param coupon  락 없이 조회한 쿠폰. 수량은 이미 낡은 값일 수 있다
     * @param history 저장할 발급 이력. 저장 후 id 가 채워진다
     */
    void issue(Coupon coupon, CouponHistory history);
}
