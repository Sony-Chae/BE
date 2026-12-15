package com.sonchae.product.scheduler;

import com.sonchae.product.service.BestSellerService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 최근 3일 판매 순위를 1분마다 다시 계산한다 (앱 시작 직후 1회 포함). */
@Slf4j
@Component
@RequiredArgsConstructor
public class BestSellerScheduler {

    private final BestSellerService bestSellerService;

    @Scheduled(initialDelay = 0, fixedDelay = 60 * 1000)
    public void refresh() {
        try {
            bestSellerService.refresh();
        } catch (RuntimeException e) {
            log.error("판매 순위 계산 실패", e);
        }
    }
}
