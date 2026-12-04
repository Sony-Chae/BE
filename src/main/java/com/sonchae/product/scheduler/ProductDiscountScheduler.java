package com.sonchae.product.scheduler;

import com.sonchae.product.service.ProductDiscountService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 할인 상품 로테이션. 매일 자정에 "회차가 끝났는지" 확인하고, 끝났으면 교체한다.
 * cron 의 일(day) 필드로 3일 간격을 주면 월말(31일 → 1일)에 주기가 깨지므로,
 * 회차 시작일을 DB(product_discount.started_at)에 두고 매일 비교한다.
 * 앱이 뜰 때도 한 번 확인해서, 처음 띄운 DB 나 오래 꺼져 있던 경우 바로 채운다.
 *
 * 인스턴스가 여러 대가 되면 동시에 교체할 수 있으니 그때는 분산 락(ShedLock 등)을 붙인다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "product.discount.enabled", havingValue = "true")
public class ProductDiscountScheduler {

    private final ProductDiscountService productDiscountService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        rotate();
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void rotate() {
        try {
            productDiscountService.rotateIfDue();
        } catch (RuntimeException e) {
            // 실패해도 기존 회차는 롤백으로 그대로 남는다. 다음 날 자정에 다시 시도
            log.error("상품 할인 회차 교체 실패", e);
        }
    }
}
