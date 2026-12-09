package com.sonchae.coupon.service.issuer;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기본 발급 방식: 조건부 UPDATE. 수량 확인과 +1 을 SQL 하나로 끝낸다. 바뀐 행이 0 이면 매진이라 재시도가 필요 없다 (낙관적 락이 아니다).
 * UPDATE 도 행을 잠그고 커밋할 때 풀지만, 비관적 락보다 DB 왕복이 한 번 적어 잠그는 시간이 짧다.
 */
@Component
@ConditionalOnProperty(name = "coupon.issue.strategy", havingValue = "conditional-update", matchIfMissing = true)
@RequiredArgsConstructor
public class ConditionalUpdateCouponIssuer implements CouponIssuer {

    private final CouponMapper couponMapper;

    @Override
    @Transactional
    public void issue(Coupon coupon, CouponHistory history) {
        if (couponMapper.increaseIssuedQuantityIfAvailable(coupon.getId()) == 0) {
            throw new GeneralException(CouponErrorCode._COUPON_SOLD_OUT);
        }
        try {
            couponMapper.insertHistory(history);
        } catch (DuplicateKeyException e) {
            throw new GeneralException(CouponErrorCode._COUPON_ALREADY_ISSUED); // 롤백되며 수량도 되돌아간다
        }
    }
}
