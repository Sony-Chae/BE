package com.sonchae.aicart.scheduler;

import com.sonchae.aicart.service.AiCartDraftNotifier;
import com.sonchae.aicart.service.AiCartDraftStore;
import com.sonchae.aicart.service.AiCartDraftStore.FailedDraft;
import java.time.Duration;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 멈춘 준비 정리. 초안 처음 계산은 서버 안 (가상 스레드) 에서만 도니, 계산 중에 서버가 꺼지면 아무도 끝내지 않아
 * 초안이 계속 "준비 중" 으로 남는다. 준비가 걸릴 수 있는 시간보다 오래 준비 중인 초안을 실패로 바꾸고 실패 알림을 보낸다
 * (사용자는 다시 요청한다). 여러 서버여도 상태를 "준비 중일 때만" 바꾸니 한 초안은 한 번만 바뀌고 한 번만 알린다.
 */
@Slf4j
@Component
public class AiCartDraftRecoveryScheduler {

    private static final int BATCH = 100;

    private final AiCartDraftStore draftStore;
    private final AiCartDraftNotifier notifier;
    private final Duration staleAfter;

    /** @param staleAfter 이보다 오래 준비 중이면 멈춘 것으로 본다. 처음 보는 메뉴 준비가 길어도 1분 안쪽이라 넉넉히 */
    public AiCartDraftRecoveryScheduler(AiCartDraftStore draftStore, AiCartDraftNotifier notifier,
                                        @Value("${ai-cart.draft.stale-after:5m}") Duration staleAfter) {
        this.draftStore = draftStore;
        this.notifier = notifier;
        this.staleAfter = staleAfter;
    }

    @Scheduled(initialDelay = 60 * 1000, fixedDelay = 60 * 1000)
    public void failStalePreparing() {
        try {
            List<FailedDraft> failed = draftStore.failStalePreparing(staleAfter, BATCH);
            for (FailedDraft draft : failed) {
                notifier.notifyPrepared(draft.userId(), draft.draftId(), draft.menuNames(), false);
            }
            if (!failed.isEmpty()) {
                log.warn("멈춘 AI 장바구니 준비 {}개를 실패로 정리", failed.size());
            }
        } catch (RuntimeException e) {
            log.error("멈춘 AI 장바구니 준비 정리 실패", e);
        }
    }
}
