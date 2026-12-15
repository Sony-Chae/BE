package com.sonchae.coupon.service;

import com.sonchae.coupon.domain.OwnedCoupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 받은 쿠폰의 사용·반환. 재고와 같은 방식이다: 주문서는 고르기만 하고, 결제할 때 사용 처리한다.
 * 그래서 주문서만 만들고 나가도 쿠폰이 묶이지 않는다.
 */
@Service
@RequiredArgsConstructor
public class CouponUsageService {

    private final CouponMapper couponMapper;
    private final Clock clock;

    /** 지금 쓸 수 있는 내 쿠폰 (사용 기한이 빠른 순) */
    @Transactional(readOnly = true)
    public List<OwnedCoupon> getUsableCoupons(Long userId) {
        return couponMapper.findUsableCoupons(userId, LocalDateTime.now(clock));
    }

    /** 내 쿠폰 한 장. 없거나 남의 쿠폰이면 404 */
    @Transactional(readOnly = true)
    public OwnedCoupon getOwnedCoupon(Long userId, Long couponHistoryId) {
        return couponMapper.findOwnedCoupon(userId, couponHistoryId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
    }

    /**
     * 결제 트랜잭션 안에서 쿠폰을 사용 처리한다. 다른 주문이 먼저 썼으면 409 이고 결제 전체가 롤백된다.
     * 같은 주문이 다시 부르는 것은 허용한다 (토스 결제창을 두 번 연 경우).
     *
     * 사용 기한은 다시 보지 않는다. 주문서가 할인 금액을 확정했고 주문서 유효시간이 10분이라, 그 사이 기한이 지나도 인정한다.
     *
     * @param couponHistoryIds 오름차순. 락 순서를 고정해 데드락을 막는다
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void use(List<Long> couponHistoryIds, Long orderId) {
        for (Long couponHistoryId : couponHistoryIds) {
            if (couponMapper.markUsed(couponHistoryId, orderId) == 0)
                throw new GeneralException(CouponErrorCode._COUPON_ALREADY_USED);
        }
    }

    /** 이 주문에 쓴 쿠폰을 모두 돌려준다. 쓴 쿠폰이 없으면 아무 일도 없다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public void release(Long orderId) {
        couponMapper.releaseByOrderId(orderId);
    }
}
