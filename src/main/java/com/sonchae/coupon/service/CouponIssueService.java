package com.sonchae.coupon.service;

import com.sonchae.coupon.controller.dto.response.MyCouponResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.coupon.service.gate.CouponGate;
import com.sonchae.coupon.service.issuer.CouponIssuer;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 쿠폰 발급 진입점. CouponGate 를 통과한 요청만 DB 로 가고, DB 경합 구간은 CouponIssuer 에 맡긴다 (트랜잭션도 issuer 안에서 연다).
 */
@Service
@RequiredArgsConstructor
public class CouponIssueService {

    private final CouponMapper couponMapper;
    private final CouponGate couponGate;
    private final CouponIssuer couponIssuer;
    private final Clock clock;

    public MyCouponResponse issue(Long userId, Long couponId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return couponGate.pass(couponId, userId, now, () -> issueInDb(userId, couponId, now));//pass먼저 실행 후 연이어 issueInDb실행
    }

    private MyCouponResponse issueInDb(Long userId, Long couponId, LocalDateTime now) {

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
