package com.sonchae.coupon.service;

import com.sonchae.coupon.controller.dto.response.CouponStockResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 남은 수량 폴링. 모두에게 같은 값이라 서버 메모리에 1초 캐시한다: 보는 사람이 몇 명이든 쿠폰당 DB 조회는 서버마다 초당 1번 이하.
 *
 * - @Transactional 을 붙이지 않는다. 붙이면 캐시에 값이 있어도 요청마다 DB 커넥션을 잡는다 (그래서 CouponService 와 분리)
 * - 응답이 아니라 쿠폰을 캐시하고 상태는 매번 계산한다. 늦을 수 있는 것은 수량뿐이고 오픈·마감은 제시각에 바뀐다
 * - 화면 표시용이다. 실제 발급 가능 여부는 쿠폰 받기 요청에서 관문과 DB 가 판정한다
 */
@Service
@RequiredArgsConstructor
public class CouponStockService {

    static final Duration TTL = Duration.ofSeconds(1);

    private final CouponMapper couponMapper;
    private final Clock clock;
    /** 존재하는 쿠폰만 담긴다 (없는 id 는 예외라 저장되지 않음) */
    private final ConcurrentMap<Long, CachedCoupon> cache = new ConcurrentHashMap<>();

    public CouponStockResponse getStock(Long couponId) {
        LocalDateTime now = LocalDateTime.now(clock);
        CachedCoupon cached = cache.get(couponId);
        if (cached == null || cached.isStale(now)) {
            // 만료 순간에 요청이 몰려도 compute 가 한 명만 DB 로 보내고 나머지는 그 결과를 쓴다
            cached = cache.compute(couponId, (id, current) ->
                    current == null || current.isStale(now) ? load(id) : current);
        }
        return CouponStockResponse.of(cached.coupon(), now);
    }

    private CachedCoupon load(Long couponId) {
        Coupon coupon = couponMapper.findById(couponId)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
        return CachedCoupon.of(coupon, LocalDateTime.now(clock));
    }

    private record CachedCoupon(Coupon coupon, LocalDateTime loadedAt) {

        static CachedCoupon of(Coupon coupon, LocalDateTime loadedAt) {
            return new CachedCoupon(coupon, loadedAt);
        }

        boolean isStale(LocalDateTime now) {
            return !now.isBefore(loadedAt.plus(TTL));
        }
    }
}
