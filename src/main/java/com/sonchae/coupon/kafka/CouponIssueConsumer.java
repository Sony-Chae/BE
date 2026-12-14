package com.sonchae.coupon.kafka;

import com.sonchae.coupon.service.CouponIssueBatchService;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * coupon-issue 토픽을 비운다(드레인). 한 번에 최대 max-poll-records(500)건을 받아 쿠폰별로 묶어 저장한다.
 * 리스너가 정상으로 끝나면 이 배치의 오프셋을 커밋한다. 예외가 나면 커밋하지 않고 배치 전체를 다시 받는다
 * (CouponKafkaConfig 의 에러 핸들러: 1초 간격 3번 재시도 → 그래도 실패하면 coupon-issue.DLT 로).
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
@RequiredArgsConstructor
public class CouponIssueConsumer {

    private final CouponIssueBatchService batchService;

    @KafkaListener(topics = CouponKafkaConfig.ISSUE_TOPIC, batch = "true")
    public void consume(List<ConsumerRecord<String, CouponIssueMessage>> records) {
        Map<Long, List<CouponIssueMessage>> byCoupon = new LinkedHashMap<>();
        for (ConsumerRecord<String, CouponIssueMessage> record : records) {
            CouponIssueMessage message = record.value();
            if (message == null) { // JSON 이 깨져 읽지 못한 메시지. 다시 받아도 못 읽으니 기록만 하고 넘어간다
                log.error("읽을 수 없는 발급 신청 건너뜀: partition={}, offset={}", record.partition(), record.offset());
                continue;
            }
            byCoupon.computeIfAbsent(message.couponId(), id -> new ArrayList<>()).add(message);
        }

        // 쿠폰마다 트랜잭션 하나. 앞 쿠폰이 커밋된 뒤 뒤 쿠폰에서 실패해 배치를 다시 받아도, 이미 저장된 회원은 건너뛴다
        byCoupon.forEach((couponId, messages) -> {
            int saved = batchService.save(couponId, messages);
            log.debug("발급 신청 저장: couponId={}, 신청 {}건, 저장 {}건", couponId, messages.size(), saved);
        });
    }
}
