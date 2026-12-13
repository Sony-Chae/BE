package com.sonchae.coupon.kafka;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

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
    /** 재시도해도 저장하지 못한 신청을 옮겨 두는 곳. 원인을 고친 뒤 다시 보내거나 보상한다 */
    public static final String ISSUE_DLT = ISSUE_TOPIC + ".DLT";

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

    /** 실패한 메시지를 원래와 같은 번호의 파티션으로 보내므로 파티션 수를 맞춘다 */
    @Bean
    public NewTopic couponIssueDeadLetterTopic() {
        return TopicBuilder.name(ISSUE_DLT).partitions(3).replicas(1).build();
    }

    /**
     * 저장 중 예외(DB 장애 등)가 나면 배치를 1초 간격으로 3번 다시 처리하고, 그래도 실패하면 그 배치의 메시지를 DLT 로 옮긴 뒤 넘어간다.
     * 넘어가지 않으면 같은 배치에서 계속 막혀 뒤의 신청이 영영 저장되지 않는다
     */
    @Bean
    public CommonErrorHandler couponIssueErrorHandler(KafkaOperations<Object, Object> kafkaOperations,
                                                      CouponIssueMetrics metrics) {
        DeadLetterPublishingRecoverer toDeadLetter = new DeadLetterPublishingRecoverer(kafkaOperations);
        return new DefaultErrorHandler((record, exception) -> {
            toDeadLetter.accept(record, exception);
            metrics.recordDeadLetter(); // 측정이 유효한지 볼 때 0 이어야 한다
        }, new FixedBackOff(1_000L, 3));
    }
}
