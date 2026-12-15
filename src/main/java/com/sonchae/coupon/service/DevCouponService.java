package com.sonchae.coupon.service;

import com.sonchae.coupon.controller.dto.response.CouponResponse;
import com.sonchae.coupon.controller.dto.response.DevCouponResultResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.coupon.service.gate.CouponGate;
import com.sonchae.coupon.service.gate.CouponGateStore;
import com.sonchae.coupon.service.gate.NoCouponGate;
import com.sonchae.coupon.service.issuer.CouponIssuer;
import com.sonchae.coupon.service.processor.CouponIssueProcessor;
import com.sonchae.coupon.service.processor.KafkaCouponIssueProcessor;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 부하 테스트용 쿠폰 준비·결과 확인. loadtest 프로필 전용. 매번 새 쿠폰을 만들어 이전 테스트 기록을 지울 필요가 없다. */
@Profile("loadtest")
@Service
@RequiredArgsConstructor
public class DevCouponService {

    private final CouponMapper couponMapper;
    private final CouponGate couponGate;
    private final CouponGateStore couponGateStore;
    private final CouponIssueProcessor couponIssueProcessor;
    private final CouponIssuer couponIssuer;
    private final Clock clock;

    /** 바로 열리고 1시간 뒤 발급 마감되는 쿠폰. 마감되면 쿠폰 목록에서 빠진다. */
    @Transactional
    public CouponResponse create(int totalQuantity) {
        LocalDateTime now = LocalDateTime.now(clock);
        Coupon coupon = Coupon.create("부하 테스트", totalQuantity, now, now.plusHours(1), now);
        couponMapper.insert(coupon);
        return CouponResponse.of(coupon, now);
    }

    @Transactional(readOnly = true)
    public DevCouponResultResponse getResult(Long couponId) {
        Coupon coupon = couponMapper.findById(couponId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
        // kafka 모드는 CouponIssuer 를 쓰지 않고 컨슈머가 따로 저장한다
        Object saver = couponIssueProcessor instanceof KafkaCouponIssueProcessor ? couponIssueProcessor : couponIssuer;
        String issuer = name(couponGate) + " + " + name(saver);
        Integer gateIssuedCount = couponGate instanceof NoCouponGate ? null : couponGateStore.issuedCount(couponId);
        return DevCouponResultResponse.of(issuer, coupon, gateIssuedCount, couponMapper.countHistory(couponId));
    }

    /** 프록시가 아닌 실제 구현체 이름 */
    private static String name(Object bean) {
        return AopUtils.getTargetClass(bean).getSimpleName();
    }
}
