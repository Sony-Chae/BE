package com.sonchae.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sonchae.notification.domain.Notification;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

class NotificationStreamServiceTest {

    private final NotificationStreamService service = new NotificationStreamService();

    @Test
    void 같은_회원의_탭마다_보내고_다른_회원에게는_보내지_않는다() throws Exception {
        SseEmitter tab1 = service.register(1L, mock(SseEmitter.class));
        SseEmitter tab2 = service.register(1L, mock(SseEmitter.class));
        SseEmitter other = service.register(2L, mock(SseEmitter.class));

        service.onCreated(eventFor(1L));

        verify(tab1, timeout(1000).times(2)).send(any(SseEmitter.SseEventBuilder.class)); // connected + notification
        verify(tab2, timeout(1000).times(2)).send(any(SseEmitter.SseEventBuilder.class));
        verify(other, after(100).times(1)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void 전송에_실패한_연결만_정리하고_나머지는_계속_받는다() throws Exception {
        SseEmitter broken = service.register(1L, mock(SseEmitter.class));
        SseEmitter alive = service.register(1L, mock(SseEmitter.class));
        willThrow(new IOException("Broken pipe")).given(broken).send(any(SseEmitter.SseEventBuilder.class));

        service.sendHeartbeat();
        await().untilAsserted(() -> assertThat(service.connectionCount(1L)).isEqualTo(1));
        service.onCreated(eventFor(1L));

        verify(alive, timeout(1000).times(3)).send(any(SseEmitter.SseEventBuilder.class));
        verify(broken, times(2)).send(any(SseEmitter.SseEventBuilder.class));
    }

    @Test
    void 접속하지_않은_회원이면_아무_일도_없다() {
        service.onCreated(eventFor(99L));
        assertThat(service.connectionCount(99L)).isZero();
    }

    private static NotificationsCreatedEvent eventFor(Long userId) {
        return NotificationsCreatedEvent.from(List.of(
                Notification.restock(userId, 10L, "두부", LocalDateTime.of(2026, 12, 15, 23, 50))));
    }
}
