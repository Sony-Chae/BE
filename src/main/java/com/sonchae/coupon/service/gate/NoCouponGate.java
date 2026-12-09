package com.sonchae.coupon.service.gate;

import java.time.LocalDateTime;
import java.util.function.Supplier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** 관문 없음. 모든 요청이 DB 까지 간다 (Redis 와 비교용). */
@Component
@ConditionalOnProperty(name = "coupon.issue.gate", havingValue = "none")
public class NoCouponGate implements CouponGate {

    @Override
    public <T> T pass(Long couponId, Long userId, LocalDateTime now, Supplier<T> issueInDb) {
        return issueInDb.get();
    }
}
