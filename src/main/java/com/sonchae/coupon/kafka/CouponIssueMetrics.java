package com.sonchae.coupon.kafka;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Kafka 모드 저장 쪽 지표. 응답(202)은 빨라져도 실제 발급(DB 저장)은 뒤에서 일어나므로, 얼마나 밀려서 저장됐는지를 따로 본다.
 * 지표는 앱이 뜰 때 0 으로 미리 만들어 둔다. 처음 값이 들어올 때 생기면 Prometheus rate 가 첫 구간을 놓친다.
 */
@Component
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
public class CouponIssueMetrics {

    private final Clock clock;
    private final DistributionSummary batchSize;
    private final Counter saved;
    private final Timer saveDelay;
    private final Counter deadLetter;

    public CouponIssueMetrics(MeterRegistry registry, Clock clock) {
        this.clock = clock;
        this.batchSize = DistributionSummary.builder("coupon.issue.batch.size")
                .description("커밋 한 번에 저장하려고 묶은 신청 수 (쿠폰별)")
                .register(registry);
        this.saved = Counter.builder("coupon.issue.saved")
                .description("DB 에 저장된 발급 수")
                .register(registry);
        this.saveDelay = Timer.builder("coupon.issue.save.delay")
                .description("신청 시각부터 DB 커밋까지 걸린 시간 (사용자가 실제로 쿠폰을 갖게 되기까지)")
                .publishPercentileHistogram()
                .maximumExpectedValue(Duration.ofSeconds(60))
                .register(registry);
        this.deadLetter = Counter.builder("coupon.issue.dead.letter")
                .description("재시도해도 저장하지 못해 DLT 로 옮긴 신청 수")
                .register(registry);
    }

    /** 커밋이 끝난 뒤 부른다 */
    public void recordSaved(int batch, int savedCount, List<LocalDateTime> requestedAts) {
        batchSize.record(batch);
        saved.increment(savedCount);
        LocalDateTime now = LocalDateTime.now(clock);
        requestedAts.forEach(requestedAt -> saveDelay.record(Duration.between(requestedAt, now)));
    }

    public void recordDeadLetter() {
        deadLetter.increment();
    }
}
