package com.sonchae.coupon.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * 쿠폰 비동기 발급(coupon.issue.mode=kafka)용 Kafka 설정.
 * sync 모드에서는 이 설정과 프로듀서·컨슈머 빈이 만들어지지 않아 Kafka 없이 앱이 뜬다.
 *
 * kafka 모드는 Redis 관문이 기간·중복·수량을 확인해 주는 것을 전제로 DB 를 보지 않고 바로 발행한다.
 * 관문이 없으면(gate=none) 아무도 수량을 확인하지 않아 신청이 무제한으로 쌓이므로 기동을 막는다.
 */
@Configuration
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
public class CouponKafkaConfig {

    public static final String ISSUE_TOPIC = "coupon-issue";

    public CouponKafkaConfig(@Value("${coupon.issue.gate:redis}") String gate) {
        if (!"redis".equals(gate)) {
            throw new IllegalStateException(
                    "coupon.issue.mode=kafka 는 coupon.issue.gate=redis 와 함께 써야 합니다 (현재 gate=" + gate + ")");
        }
    }

    /**
     * 메시지 키는 couponId 라 한 쿠폰의 발급은 한 파티션에 모이고, 컨슈머 하나가 묶어서 저장한다.
     * 파티션은 여러 쿠폰을 동시에 열 때 나눠 받기 위한 것
     */
    @Bean
    public NewTopic couponIssueTopic() {
        return TopicBuilder.name(ISSUE_TOPIC).partitions(3).replicas(1).build();
    }
}
