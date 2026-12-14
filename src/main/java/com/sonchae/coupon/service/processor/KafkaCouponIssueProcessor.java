package com.sonchae.coupon.service.processor;

import com.sonchae.coupon.controller.dto.response.CouponIssuePendingResponse;
import com.sonchae.coupon.kafka.CouponIssueMessage;
import com.sonchae.coupon.kafka.CouponIssueProducer;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Kafka 방식: DB 를 보지 않고 발급 신청만 Kafka 로 보낸 뒤 바로 202 로 응답한다. 저장은 컨슈머가 모아서 한다.
 * 기간·중복·수량은 앞의 Redis 관문(coupon-enter.lua)이 이미 확인했으므로 여기서 쿠폰을 다시 조회하지 않는다.
 * 그래서 요청 처리 중에는 DB 커넥션을 쓰지 않는다 (Redis 에 쿠폰이 없어 처음 적재할 때만 예외).
 */
@Component
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
@RequiredArgsConstructor
public class KafkaCouponIssueProcessor implements CouponIssueProcessor {

    private final CouponIssueProducer producer;

    @Override
    public CouponIssuePendingResponse process(Long userId, Long couponId, LocalDateTime now) {
        producer.send(CouponIssueMessage.of(couponId, userId, now));
        return CouponIssuePendingResponse.of(couponId, now);
    }
}
