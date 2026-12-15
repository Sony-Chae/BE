package com.sonchae.notification.service;

import com.sonchae.notification.controller.dto.response.NotificationSettingResponse;
import com.sonchae.notification.mapper.NotificationSettingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원의 알림 켜기·끄기. 기본은 켜짐이고, 꺼져 있으면 새 알림을 만들지도 보내지도 않는다. */
@Service
@RequiredArgsConstructor
public class NotificationSettingService {

    private final NotificationSettingMapper notificationSettingMapper;

    @Transactional(readOnly = true)
    public NotificationSettingResponse getSetting(Long userId) {
        return NotificationSettingResponse.from(isEnabled(userId));
    }

    @Transactional
    public NotificationSettingResponse update(Long userId, boolean enabled) {
        notificationSettingMapper.upsert(userId, enabled);
        return NotificationSettingResponse.from(enabled);
    }

    @Transactional(readOnly = true)
    public boolean isEnabled(Long userId) {
        return notificationSettingMapper.findEnabled(userId).orElse(true);
    }
}
