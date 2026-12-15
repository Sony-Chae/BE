package com.sonchae.notification.scheduler;

import com.sonchae.notification.service.NotificationStreamService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 열린 SSE 연결에 20초마다 확인 신호를 보낸다 (Nginx 기본 60초 무응답 종료보다 짧게). */
@Component
@RequiredArgsConstructor
public class NotificationHeartbeatScheduler {

    private final NotificationStreamService notificationStreamService;

    @Scheduled(fixedDelay = 20 * 1000)
    public void heartbeat() {
        notificationStreamService.sendHeartbeat();
    }
}
