package com.sonchae.notification.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.notification.controller.dto.request.NotificationSettingRequest;
import com.sonchae.notification.controller.dto.response.NotificationSettingResponse;
import com.sonchae.notification.controller.specification.NotificationSettingSpecification;
import com.sonchae.notification.service.NotificationSettingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users/me/notification-settings")
@RequiredArgsConstructor
public class NotificationSettingController implements NotificationSettingSpecification {

    private final NotificationSettingService notificationSettingService;

    @GetMapping
    public ResponseEntity<NotificationSettingResponse> getNotificationSetting(@LoginUser Long userId) {
        return ResponseEntity.ok(notificationSettingService.getSetting(userId));
    }

    @PutMapping
    public ResponseEntity<NotificationSettingResponse> updateNotificationSetting(
            @LoginUser Long userId,
            @Valid @RequestBody NotificationSettingRequest request) {
        return ResponseEntity.ok(notificationSettingService.update(userId, request.enabled()));
    }
}
