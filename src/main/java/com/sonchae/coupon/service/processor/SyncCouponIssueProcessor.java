package com.sonchae.coupon.service.processor;

import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.coupon.service.issuer.CouponIssuer;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 기본 방식: 요청 안에서 바로 DB 에 저장한다. 당첨자마다 쿠폰 한 행을 UPDATE 하므로 당첨자가 몰리면 그 행에서 줄을 선다.
 * DB 경합 구간(수량 차감 + 이력 저장)과 트랜잭션은 CouponIssuer 가 맡는다.
 */
@Component
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "sync", matchIfMissing = true)
@RequiredArgsConstructor
public class SyncCouponIssueProcessor implements CouponIssueProcessor {

    private final CouponMapper couponMapper;
    private final CouponIssuer couponIssuer;

    @Override
    public MyCouponResponse process(Long userId, Long couponId, LocalDateTime now) {
        Coupon coupon = couponMapper.findById(couponId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));

        coupon.validateIssuePeriod(now);
        // 이미 매진이면 쿠폰 행을 잠그려고 줄 서지 않고 바로 끝낸다. 발급 수량은 줄지 않아 낡은 값이어도 매진 판정은 맞다
        if (coupon.isSoldOut()) throw new GeneralException(CouponErrorCode._COUPON_SOLD_OUT);

        CouponHistory history = CouponHistory.create(couponId, userId, now);
        couponIssuer.issue(coupon, history);
        return MyCouponResponse.of(coupon, history);
    }
}
