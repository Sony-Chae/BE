package com.sonchae.payment.service;

import com.sonchae.payment.constants.PgPurpose;
import com.sonchae.payment.constants.ReconcileOutcome;
import com.sonchae.payment.mapper.PgTransactionMapper;
import com.sonchae.payment.mapper.dto.StaleTransactionRow;
import com.sonchae.payment.toss.TossReconcileProperties;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 대사(對帳) — <b>두 장부를 마주 놓고 맞춘다.</b> 우리 기록과 토스 기록을 비교해
 * 어긋난 것을 찾아 우리를 토스에 맞춘다.
 *
 * <p>외부 시스템과 우리 DB 를 한 트랜잭션으로 묶을 수 없으므로 (dual write)
 * "항상 일치" 를 포기하고 "결국 일치" 를 만든다. 그 성립 조건이 셋이고 이 클래스가 셋째다.
 *
 * <pre>
 * ① 어긋난 것을 발견할 수 있다    status(우리 판단) 와 pg_status(토스 원문) 를 따로 들고 있다
 * ② 복구가 멱등하다              uk_ledger_ref · 조건부 전이. 몇 번 돌려도 결과가 하나다
 * ③ 복구를 반드시 돌린다          ← 이것
 * </pre>
 *
 * <p><b>웹훅과의 관계</b>: 웹훅은 토스가 밀어주고(push) 이것은 우리가 물어본다(pull).
 * 복구 로직은 같은 것을 공유하고({@code reconcile}), 웹훅은 유실되면 아무도 안 알려주는
 * 반면 이것은 유실이 없다. <b>웹훅은 속도고 대사가 본체다.</b>
 *
 * <p><b>스케줄러를 컨트롤러와 같은 층으로 본다.</b> 둘 다 외부 트리거를 서비스로 전달한다 —
 * 그래서 조율 서비스를 주입받는 것이 "서비스끼리 주입하지 않는다" 규칙에 어긋나지 않는다
 * (서비스는 이 클래스를 모르므로 순환도 생기지 않는다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(TossReconcileProperties.class)
public class TossReconciler {

    private final TossReconcileProperties properties;
    private final PgTransactionMapper pgTransactionMapper;
    private final ChargeService chargeService;
    private final PaymentService paymentService;

    /**
     * 주기마다 오래 머문 거래를 찾아 건별로 맞춘다.
     *
     * <p>한 건이 실패해도 나머지를 계속한다 — 외부 호출이라 일시적 실패가 정상이고,
     * 하나 때문에 전체가 멈추면 밀린 건이 영구히 남는다. 실패한 건은 다음 주기에 다시 본다.
     */
    @Scheduled(fixedDelayString = "${toss.reconcile.interval}")
    public void reconcile() {
        if (!properties.enabled()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        List<StaleTransactionRow> targets = pgTransactionMapper.findStale(
                now.minus(properties.confirmingAfter()),
                now.minus(properties.requestedAfter()),
                properties.batchSize());
        if (targets.isEmpty()) {
            return;
        }

        Map<ReconcileOutcome, Integer> counts = new EnumMap<>(ReconcileOutcome.class);
        for (StaleTransactionRow target : targets) {
            ReconcileOutcome outcome = reconcileOne(target);
            counts.merge(outcome, 1, Integer::sum);
        }
        // 분포를 한 줄로 남긴다 — APPLIED 가 꾸준히 나오면 미정합이 계속 생긴다는 뜻이다
        log.info("대사 완료 대상={} 결과={}", targets.size(), counts);
    }

    private ReconcileOutcome reconcileOne(StaleTransactionRow target) {
        try {
            if (target.purpose() == PgPurpose.WALLET_CHARGE) {
                return chargeService.findChargeForReconcile(target.pgOrderId())
                        .map(chargeService::reconcile)
                        .orElse(ReconcileOutcome.MISMATCH);
            }
            return paymentService.findPgPaymentForReconcile(target.id())
                    .map(paymentService::reconcilePg)
                    .orElse(ReconcileOutcome.MISMATCH);
        } catch (RuntimeException e) {
            // 한 건의 실패가 나머지를 막지 않는다. 다음 주기에 다시 본다
            log.error("대사 실패 id={} purpose={} orderId={}",
                    target.id(), target.purpose(), target.pgOrderId(), e);
            return ReconcileOutcome.ERROR;
        }
    }
}
