package com.sonchae.coupon.service;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.kafka.CouponIssueMessage;
import com.sonchae.coupon.kafka.CouponIssueMetrics;
import com.sonchae.coupon.mapper.CouponMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Kafka 모드에서 컨슈머가 모은 발급 신청을 쿠폰별로 한 번에 저장한다.
 * sync 모드는 당첨자마다 [UPDATE +1 → INSERT → 커밋] 을 하며 쿠폰 행에서 줄을 서지만, 여기서는 수백 명을
 * [잠금 → INSERT 여러 행 → UPDATE +N → 커밋] 한 번으로 끝낸다. 한 쿠폰은 한 파티션·한 컨슈머만 맡아 이 행을 두고 경쟁하지 않는다.
 *
 * 같은 메시지가 다시 와도(재시도·재전송) 안전하다: 이미 받은 회원은 uk_coupon_user 로 건너뛰고, 수량은 실제로 들어간 수만큼만 올린다.
 */
@Slf4j
@Service
@ConditionalOnProperty(name = "coupon.issue.mode", havingValue = "kafka")
@RequiredArgsConstructor
public class CouponIssueBatchService {

    private final CouponMapper couponMapper;
    private final CouponIssueMetrics metrics;

    /**
     * @param messages 한 쿠폰의 발급 신청. 도착 순서대로
     * @return 실제로 저장된 수
     */
    @Transactional
    public int save(Long couponId, List<CouponIssueMessage> messages) {
        Optional<Coupon> found = couponMapper.findByIdForUpdate(couponId);
        if (found.isEmpty()) {
            log.error("발급 신청 저장 건너뜀: 없는 쿠폰 couponId={}, 신청 {}건", couponId, messages.size());
            return 0;
        }

        List<CouponHistory> histories = toHistories(couponId, messages);
        // Redis 가 수량을 지키지만, Redis 데이터가 저장 전에 사라져 DB 기준으로 다시 채워지면 자리를 더 내줄 수 있다.
        // 최종 기준인 DB 의 남은 수량까지만 먼저 온 순서로 저장한다
        int remaining = found.get().remainingQuantity();
        if (histories.size() > remaining) {
            log.warn("발급 신청이 남은 수량보다 많아 일부 버림: couponId={}, 신청 {}건, 남은 수량 {}",
                    couponId, histories.size(), remaining);
            histories = histories.subList(0, Math.max(remaining, 0));
        }
        if (histories.isEmpty()) return 0;

        int saved = couponMapper.insertHistoriesIgnoringDuplicates(histories);
        if (saved > 0) couponMapper.increaseIssuedQuantity(couponId, saved);
        recordAfterCommit(histories, saved);
        return saved;
    }

    /** 저장 지연은 커밋까지 재야 하므로 커밋 뒤에 기록한다. 롤백되면 기록하지 않는다 */
    private void recordAfterCommit(List<CouponHistory> histories, int saved) {
        List<LocalDateTime> requestedAts = histories.stream().map(CouponHistory::getIssuedAt).toList();
        Runnable record = () -> metrics.recordSaved(histories.size(), saved, requestedAts);
        if (!TransactionSynchronizationManager.isSynchronizationActive()) { // 트랜잭션 없이 불린 경우 (단위 테스트)
            record.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                record.run();
            }
        });
    }

    /** 같은 회원의 신청이 한 배치에 두 번 있으면(재전송) 먼저 온 것만 남긴다 */
    private List<CouponHistory> toHistories(Long couponId, List<CouponIssueMessage> messages) {
        Map<Long, CouponHistory> byUser = new LinkedHashMap<>();
        for (CouponIssueMessage m : messages) {
            byUser.putIfAbsent(m.userId(), CouponHistory.create(couponId, m.userId(), m.requestedAt()));
        }
        return List.copyOf(byUser.values());
    }
}
