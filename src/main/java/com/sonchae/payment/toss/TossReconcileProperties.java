package com.sonchae.payment.toss;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 대사(對帳) 설정. <b>전부 초기 추정치다</b> — 실제 분포를 보고 조정한다.
 *
 * @param enabled         끌 수 있어야 한다. 테스트와 실험 중에 배치가 데이터를 바꾸면 방해된다
 * @param confirmingAfter {@code CONFIRMING} 으로 머문 시간. 이보다 오래면 "응답을 못 들었다" 로 본다.
 *                        confirm 읽기 타임아웃이 15초이므로 1분이면 확실하다
 * @param requestedAfter  {@code REQUESTED} 로 머문 시간. 사용자가 결제창에 머무는 시간보다 길어야
 *                        한다 — 짧으면 결제 중인 사람의 점유를 풀어버린다
 * @param batchSize       한 주기 최대 건수. 밀려 있어도 한 번에 다 돌지 않는다 (외부 호출이 건당 1회)
 */
@ConfigurationProperties(prefix = "toss.reconcile")
public record TossReconcileProperties(
        boolean enabled,
        Duration confirmingAfter,
        Duration requestedAfter,
        int batchSize
) {
}
