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
 * 비교용으로 남겨둔 비관적 락 (기본값은 ConditionalUpdateCouponIssuer). 쿠폰 행을 SELECT ... FOR UPDATE 로 잠그고 최신 수량을 다시 읽은 뒤 발급한다.
 * 락은 커밋할 때 풀리므로 같은 쿠폰 요청은 한 번에 하나씩 처리된다. 기다리는 요청도 DB 커넥션을 쥐고 있는 것이 단점이다.
 */
@Component
@ConditionalOnProperty(name = "coupon.issue.strategy", havingValue = "pessimistic-lock")
@RequiredArgsConstructor
public class PessimisticLockCouponIssuer implements CouponIssuer {

    private final CouponMapper couponMapper;

    @Override
    @Transactional
    public void issue(Coupon coupon, CouponHistory history) {
        // 파라미터 coupon 의 수량은 낡은 값일 수 있어 쓰지 않는다. 앞 요청이 커밋할 때까지 여기서 기다린다
        Coupon locked = couponMapper.findByIdForUpdate(coupon.getId())
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
        if (locked.isSoldOut()) {
            throw new GeneralException(CouponErrorCode._COUPON_SOLD_OUT);
        }
        couponMapper.updateIssuedQuantity(locked.getId(), locked.getIssuedQuantity() + 1);
        try {
            couponMapper.insertHistory(history);
        } catch (DuplicateKeyException e) {
            throw new GeneralException(CouponErrorCode._COUPON_ALREADY_ISSUED); // 롤백되며 수량도 되돌아간다
        }
    }
}
