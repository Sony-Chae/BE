package com.sonchae.notification.service;

import com.sonchae.notification.domain.Notification;
import java.util.List;

/** 알림이 저장됐다. 커밋된 뒤 NotificationStreamService 가 접속 중인 회원에게 보낸다. */
public record NotificationsCreatedEvent(List<Notification> notifications) {

    public static NotificationsCreatedEvent from(List<Notification> notifications) {
        return new NotificationsCreatedEvent(notifications);
    }
}
