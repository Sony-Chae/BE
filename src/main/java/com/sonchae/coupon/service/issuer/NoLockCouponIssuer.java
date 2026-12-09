package com.sonchae.coupon.service.issuer;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 1단계 비교 기준: 동시성 제어 없음. <b>일부러 깨지는 버전이라 loadtest 프로필에서만 켜진다.</b>
 * 조회한 수량을 자바에서 확인하고 "조회값 + 1" 로 덮어쓴다. 동시에 같은 값을 읽은 요청이 모두 통과해 초과 발급되고,
 * 서로의 증가분을 덮어써서(lost update) issued_quantity 는 실제 발급 건수보다 작게 남는다.
 */
@Profile("loadtest")
@Component
@ConditionalOnProperty(name = "coupon.issue.strategy", havingValue = "no-lock")
@RequiredArgsConstructor
public class NoLockCouponIssuer implements CouponIssuer {

    private final CouponMapper couponMapper;

    @Override
    @Transactional
    public void issue(Coupon coupon, CouponHistory history) {
        if (coupon.isSoldOut()) {
            throw new GeneralException(CouponErrorCode._COUPON_SOLD_OUT);
        }
        couponMapper.updateIssuedQuantity(coupon.getId(), coupon.getIssuedQuantity() + 1);
        try {
            couponMapper.insertHistory(history);
        } catch (DuplicateKeyException e) {
            throw new GeneralException(CouponErrorCode._COUPON_ALREADY_ISSUED); // 롤백되며 수량도 되돌아간다
        }
    }
}
