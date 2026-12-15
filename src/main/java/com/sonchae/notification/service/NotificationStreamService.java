package com.sonchae.notification.service;

import com.sonchae.notification.controller.dto.response.NotificationResponse;
import com.sonchae.notification.domain.Notification;
import java.io.IOException;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 접속 중인 회원에게 알림을 바로 보낸다 (SSE). 알림은 이미 DB 에 있으므로 여기서 못 보내도 잃지 않는다.
 *
 * - 커밋된 뒤에만 보낸다. 롤백된 입고의 알림이 화면에 뜨는 일을 막는다
 * - 전송은 연결마다 가상 스레드에서 한다. 느린 연결 하나가 입고 요청이나 다른 회원의 알림을 붙잡지 못한다
 * - 연결 정보는 이 서버 메모리에만 있다. 서버를 여러 대로 늘리면 Redis pub/sub 으로 서버 사이 전달이 필요하다
 */
@Slf4j
@Service
public class NotificationStreamService {

    /** 액세스 토큰(15분)보다 짧게 끊어, 다시 연결할 때 토큰을 새로 확인한다 */
    static final Duration TIMEOUT = Duration.ofMinutes(10);

    /** 회원 한 명이 탭을 여러 개 열 수 있어 회원마다 연결 여러 개를 가진다 */
    private final Map<Long, Set<SseEmitter>> connections = new ConcurrentHashMap<>();
    private final ExecutorService sender = Executors.newVirtualThreadPerTaskExecutor();

    public SseEmitter connect(Long userId) {
        return register(userId, new SseEmitter(TIMEOUT.toMillis()));
    }

    SseEmitter register(Long userId, SseEmitter emitter) {
        emitter.onCompletion(() -> remove(userId, emitter));
        emitter.onTimeout(emitter::complete);
        emitter.onError(e -> remove(userId, emitter));

        // 추가와 제거를 모두 compute 로 해, 마지막 연결이 빠지는 순간 들어온 새 연결을 잃지 않는다
        connections.compute(userId, (id, emitters) -> {
            Set<SseEmitter> current = emitters == null ? ConcurrentHashMap.newKeySet() : emitters;
            current.add(emitter);
            return current;
        });
        // 바로 하나 보내야 브라우저가 연결됐다고 안다
        send(userId, emitter, SseEmitter.event().name("connected").data("ok"));
        return emitter;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCreated(NotificationsCreatedEvent event) {
        for (Notification notification : event.notifications()) {
            for (SseEmitter emitter : connections.getOrDefault(notification.getUserId(), Set.of())) {
                sender.execute(() -> send(notification.getUserId(), emitter, SseEmitter.event()
                        .name("notification")
                        .id(String.valueOf(notification.getId()))
                        .data(NotificationResponse.from(notification), MediaType.APPLICATION_JSON)));
            }
        }
    }

    /** 중간 프록시가 조용한 연결을 끊지 않게 하고, 이미 끊긴 연결을 찾아 정리한다 */
    public void sendHeartbeat() {
        connections.forEach((userId, emitters) -> emitters.forEach(emitter ->
                sender.execute(() -> send(userId, emitter, SseEmitter.event().comment("heartbeat")))));
    }

    /** 열린 연결이 있으면 서버가 끝나기를 기다리느라 종료가 늦어진다 */
    @EventListener(ContextClosedEvent.class)
    public void closeAll() {
        connections.values().forEach(emitters -> emitters.forEach(SseEmitter::complete));
    }

    int connectionCount(Long userId) {
        return connections.getOrDefault(userId, Set.of()).size();
    }

    private void send(Long userId, SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException | IllegalStateException e) { // 브라우저가 닫힘 / 이미 끝난 연결
            log.debug("SSE 전송 실패, 연결 정리 userId={}", userId);
            remove(userId, emitter);
        }
    }

    private void remove(Long userId, SseEmitter emitter) {
        connections.computeIfPresent(userId, (id, emitters) -> {
            emitters.remove(emitter);
            return emitters.isEmpty() ? null : emitters;
        });
    }
}
