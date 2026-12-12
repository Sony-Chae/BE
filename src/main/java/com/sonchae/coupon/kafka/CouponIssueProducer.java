package com.sonchae.coupon.kafka;

import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.KafkaException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 발급 신청을 coupon-issue 토픽으로 보낸다. 키는 couponId 라 한 쿠폰의 신청은 한 파티션에 순서대로 쌓인다.
 * 브로커가 받았다고 답할 때까지(acks=all) 기다린 뒤 돌아온다. 실패하면 예외를 던져 관문이 자리를 되돌리게 한다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
@RequiredArgsConstructor
public class CouponIssueProducer {

    /** delivery.timeout.ms(3초) 안에 결과가 나오므로 그보다 조금 길게 기다린다 */
    private static final long SEND_TIMEOUT_MS = 5_000;

    private final KafkaTemplate<String, CouponIssueMessage> kafkaTemplate;

    public void send(CouponIssueMessage message) {
        try {
            kafkaTemplate.send(CouponKafkaConfig.ISSUE_TOPIC, String.valueOf(message.couponId()), message)
                    .get(SEND_TIMEOUT_MS, TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {// jvm이 인터룹트 상태를 false로 지워버림
            Thread.currentThread().interrupt();// true로 복구
            throw unavailable(message, e);
        } catch (ExecutionException | TimeoutException | KafkaException e) {
            // KafkaException: 브로커가 없어 토픽 정보를 max.block.ms(2초) 안에 못 받으면 send() 가 결과를 돌려주기 전에 바로 던진다
            throw unavailable(message, e);
        }
    }

    private GeneralException unavailable(CouponIssueMessage message, Exception cause) {
        log.error("쿠폰 발급 신청 발행 실패: couponId={}, userId={}", message.couponId(), message.userId(), cause);
        return new GeneralException(CouponErrorCode._COUPON_ISSUE_UNAVAILABLE);
    }
}
