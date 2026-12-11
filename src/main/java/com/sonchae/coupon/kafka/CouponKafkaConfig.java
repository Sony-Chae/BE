package com.sonchae.coupon.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * 쿠폰 비동기 발급(coupon.issue.mode=kafka)용 Kafka 설정.
 * sync 모드에서는 이 설정과 프로듀서·컨슈머 빈이 만들어지지 않아 Kafka 없이 앱이 뜬다.
 */
@Configuration
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
public class CouponKafkaConfig {

    public static final String ISSUE_TOPIC = "coupon-issue";

    /**
     * 메시지 키는 couponId 라 한 쿠폰의 발급은 한 파티션에 모이고, 컨슈머 하나가 묶어서 저장한다.
     * 파티션은 여러 쿠폰을 동시에 열 때 나눠 받기 위한 것
     */
    @Bean
    public NewTopic couponIssueTopic() {
        return TopicBuilder.name(ISSUE_TOPIC).partitions(3).replicas(1).build();
    }
}
