package com.sonchae.aicart.service;

import com.sonchae.notification.domain.Notification;
import com.sonchae.notification.mapper.NotificationMapper;
import com.sonchae.notification.service.NotificationSettingService;
import com.sonchae.notification.service.NotificationsCreatedEvent;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 백그라운드에서 끝난 초안 준비를 알린다 (재입고 알림과 같은 길: 저장 → 커밋 뒤 SSE). 요청이 기다리는 동안 끝났으면 부르지 않는다.
 * 알림을 꺼 둔 회원에게는 보내지 않는다 (초안 화면을 다시 열면 상태가 보인다).
 */
@Component
@RequiredArgsConstructor
public class AiCartDraftNotifier {

    private final NotificationMapper notificationMapper;
    private final NotificationSettingService notificationSettingService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    /** @param menus 화면에 보일 메뉴 이름 ("부대찌개·카레라이스") */
    @Transactional
    public void notifyPrepared(Long userId, Long draftId, String menus, boolean ready) {
        if (!notificationSettingService.isEnabled(userId)) {
            return;
        }
        List<Notification> notifications = List.of(Notification.aiCartDraft(userId, draftId, menus, ready, LocalDateTime.now(clock)));
        notificationMapper.insertAll(notifications);
        eventPublisher.publishEvent(NotificationsCreatedEvent.from(notifications));
    }
}
