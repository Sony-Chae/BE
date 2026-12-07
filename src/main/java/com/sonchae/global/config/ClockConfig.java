package com.sonchae.global.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각은 이 Clock 으로 구한다: LocalDateTime.now(clock).
 * 서비스가 LocalDateTime.now() 를 직접 부르면 테스트에서 시각을 고정할 수 없다 (쿠폰 오픈·만료 판정 등).
 */
@Configuration
public class ClockConfig {

    public static final ZoneId KST = ZoneId.of("Asia/Seoul");

    @Bean
    public Clock clock() {
        return Clock.system(KST);
    }
}
