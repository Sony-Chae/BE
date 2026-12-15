package com.sonchae.notification.controller;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import com.sonchae.notification.controller.dto.request.NotificationListRequest;
import com.sonchae.notification.controller.dto.response.NotificationResponse;
import com.sonchae.notification.controller.dto.response.UnreadCountResponse;
import com.sonchae.notification.controller.specification.NotificationSpecification;
import com.sonchae.notification.service.NotificationService;
import com.sonchae.notification.service.NotificationStreamService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/users/me/notifications")
@RequiredArgsConstructor
public class NotificationController implements NotificationSpecification {

    private final NotificationService notificationService;
    private final NotificationStreamService notificationStreamService;

    @GetMapping
    public ResponseEntity<CursorResponse<NotificationResponse>> getNotifications(
            @LoginUser Long userId,
            @ParameterObject @Valid @ModelAttribute NotificationListRequest request) {
        return ResponseEntity.ok(notificationService.getNotifications(userId, request));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<UnreadCountResponse> getUnreadCount(@LoginUser Long userId) {
        return ResponseEntity.ok(notificationService.getUnreadCount(userId));
    }

    @PostMapping("/{notificationId}/read")
    public ResponseEntity<Void> readNotification(@LoginUser Long userId, @PathVariable Long notificationId) {
        notificationService.read(userId, notificationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/read-all")
    public ResponseEntity<Void> readAllNotifications(@LoginUser Long userId) {
        notificationService.readAll(userId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public ResponseEntity<SseEmitter> streamNotifications(@LoginUser Long userId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header("X-Accel-Buffering", "no") // Nginx 가 모아서 보내지 않게 한다
                .body(notificationStreamService.connect(userId));
    }
}
