package com.sonchae.coupon.service.gate;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * 기본 관문: Redis. 기간·중복·수량을 Redis 에서 먼저 확인해 당첨자만 DB 로 보낸다. 매진된 뒤의 요청은 DB 커넥션을 쓰지 않는다.
 * 최종 기준은 DB 다. Redis 데이터가 사라지거나 어긋나도 DB 의 조건부 UPDATE 와 유니크 키가 초과·중복 발급을 막는다.
 *
 * 남은 문제: 자리를 잡은 뒤 DB 저장 전에 서버가 죽으면 자리를 되돌리지 못해, Redis 키가 만료될 때까지 그만큼 덜 발급된다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "coupon.issue.gate", havingValue = "redis", matchIfMissing = true)
@RequiredArgsConstructor
public class RedisCouponGate implements CouponGate {

    private final CouponGateStore store;
    private final CouponMapper couponMapper;

    @Override
    public <T> T pass(Long couponId, Long userId, LocalDateTime now, Supplier<T> issueInDb) {
        enter(couponId, userId, now);
        try {
                return issueInDb.get();
        } catch (RuntimeException e) {
            restore(couponId, userId, e);
            throw e;
        }
    }

    private void enter(Long couponId, Long userId, LocalDateTime now) {
        CouponGateResult result = store.enter(couponId, userId, now);
        if (result == CouponGateResult.NOT_LOADED) {//없으면 디비에서 다시 끌어오고 enter다시 실행
            load(couponId);
            result = store.enter(couponId, userId, now);
        }
        switch (result) {
            case ENTERED -> { }
            case NOT_OPEN -> throw new GeneralException(CouponErrorCode._COUPON_NOT_OPEN);
            case EXPIRED -> throw new GeneralException(CouponErrorCode._COUPON_EXPIRED);
            case ALREADY_ISSUED -> throw new GeneralException(CouponErrorCode._COUPON_ALREADY_ISSUED);
            case SOLD_OUT -> throw new GeneralException(CouponErrorCode._COUPON_SOLD_OUT);
            case NOT_LOADED -> throw new IllegalStateException("쿠폰 관문 적재 실패: couponId=" + couponId);
        }
    }

    /** 첫 요청이거나 Redis 데이터가 사라졌으면 DB 의 발급 이력으로 다시 채운다. */
    private void load(Long couponId) {
        Coupon coupon = couponMapper.findById(couponId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));

        store.load(coupon, couponMapper.findIssuedUserIds(couponId));
    }

    private void restore(Long couponId, Long userId, RuntimeException cause) {
        Object code = cause instanceof GeneralException e ? e.getCode() : null;
        if (code == CouponErrorCode._COUPON_ALREADY_ISSUED) return; // 실제로 받은 회원이라 Redis 기록이 맞다
        try {
            if (code == CouponErrorCode._COUPON_SOLD_OUT) {
                store.evict(couponId); // Redis 만 자리가 남았다고 알고 있다. 다음 요청이 DB 기준으로 다시 채운다
            } else {
                store.leave(couponId, userId);
            }
        } catch (RuntimeException e) {
            log.error("쿠폰 관문 복구 실패: couponId={}, userId={}", couponId, userId, e);
        }
    }
}
