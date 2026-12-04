package com.sonchae.search.scheduler;

import com.sonchae.search.service.PopularSearchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 인기 검색어 순위를 5분마다 다시 계산한다 (앱 시작 직후 1회 포함).
 * 조회 API 가 매번 24개 키를 합치지 않도록 결과를 미리 만들어 둔다.
 * 계산 결과를 통째로 덮어쓰므로 인스턴스가 여러 대여도 결과는 같다 (중복 계산만 생김).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PopularSearchScheduler {

    private final PopularSearchService popularSearchService;

    @Scheduled(initialDelay = 0, fixedDelay = 5 * 60 * 1000)
    public void refresh() {
        try {
            popularSearchService.refreshRanking();
        } catch (RuntimeException e) {
            log.error("인기 검색어 순위 계산 실패", e);
        }
    }
}
