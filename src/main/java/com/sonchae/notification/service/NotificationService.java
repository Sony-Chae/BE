package com.sonchae.notification.service;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.NotificationErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.notification.controller.dto.request.NotificationListRequest;
import com.sonchae.notification.controller.dto.response.NotificationResponse;
import com.sonchae.notification.controller.dto.response.UnreadCountResponse;
import com.sonchae.notification.domain.Notification;
import com.sonchae.notification.mapper.NotificationMapper;
import com.sonchae.notification.mapper.dto.NotificationCursor;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 알림 목록과 읽음 처리. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public CursorResponse<NotificationResponse> getNotifications(Long userId, NotificationListRequest request) {
        NotificationCursor cursor = request.cursor() == null ? null : NotificationCursor.decode(request.cursor());

        List<Notification> rows = notificationMapper.findByUserId(userId, cursor, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<Notification> page = hasNext ? rows.subList(0, request.size()) : rows;

        String nextCursor = hasNext ? NotificationCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(page.stream().map(NotificationResponse::from).toList(), nextCursor);
    }

    @Transactional(readOnly = true)
    public UnreadCountResponse getUnreadCount(Long userId) {
        return UnreadCountResponse.from(notificationMapper.countUnread(userId));
    }

    /** 이미 읽었어도 성공. 없거나 남의 알림이면 404 */
    @Transactional
    public void read(Long userId, Long notificationId) {
        if (notificationMapper.markRead(userId, notificationId, LocalDateTime.now(clock)) == 0)
            throw new GeneralException(NotificationErrorCode._NOTIFICATION_NOT_FOUND);
    }

    @Transactional
    public void readAll(Long userId) {
        notificationMapper.markAllRead(userId, LocalDateTime.now(clock));
    }
}
