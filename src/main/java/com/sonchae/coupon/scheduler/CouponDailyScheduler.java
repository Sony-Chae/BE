package com.sonchae.coupon.scheduler;

import com.sonchae.coupon.service.CouponDailyService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 매일 자정에 그날 회차 쿠폰(12·14·16·20시)을 만든다.
 * 앱이 뜰 때도 한 번 돌려서, 자정에 꺼져 있었거나 처음 띄운 DB 면 바로 채운다 (이미 마감된 회차는 건너뜀).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "coupon.daily.enabled", havingValue = "true")
public class CouponDailyScheduler {

    private final CouponDailyService couponDailyService;

    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        createTodayCoupons();
    }

    @Scheduled(cron = "0 0 0 * * *", zone = "Asia/Seoul")
    public void createTodayCoupons() {
        try {
            int created = couponDailyService.createTodayCoupons();
            log.info("매일 회차 쿠폰 {}개 생성", created);
        } catch (RuntimeException e) {
            // 실패해도 이미 만든 회차는 남는다. 다음 자정이나 재시작 때 빠진 회차만 다시 만든다
            log.error("매일 회차 쿠폰 생성 실패", e);
        }
    }
}
