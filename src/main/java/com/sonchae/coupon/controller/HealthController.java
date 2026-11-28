package com.sonchae.coupon.controller;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 초기 세팅 확인용: MySQL(MyBatis) / Redis 연결 체크 */
@RestController
@RequiredArgsConstructor
public class HealthController {

    private final CouponMapper couponMapper;
    private final StringRedisTemplate redisTemplate;

    @GetMapping("/ping")
    public ResponseEntity<Map<String, String>> ping() {
        String redis = redisTemplate.getConnectionFactory().getConnection().ping();
        return ResponseEntity.ok(Map.of("redis", String.valueOf(redis)));
    }

    @GetMapping("/coupons/{id}")
    public ResponseEntity<Coupon> coupon(@PathVariable Long id) {
        Coupon coupon = couponMapper.findById(id)
                .orElseThrow(() -> new GeneralException(CouponErrorCode._COUPON_NOT_FOUND));
        return ResponseEntity.ok(coupon);
    }
}
