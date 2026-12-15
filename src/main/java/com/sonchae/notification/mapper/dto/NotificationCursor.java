package com.sonchae.notification.mapper.dto;

import com.sonchae.global.payload.code.error.NotificationErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.notification.domain.Notification;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** 알림 목록 커서. 최신순(id DESC) 하나라 직전 페이지 마지막 알림의 id 만 담는다 (OrderCursor 와 같은 방식). */
public record NotificationCursor(Long id) {

    public static NotificationCursor from(Notification last) {
        return new NotificationCursor(last.getId());
    }

    /** 형식이 틀리면 400 */
    public static NotificationCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return new NotificationCursor(Long.parseLong(raw));
        } catch (IllegalArgumentException e) { // Base64 오류, 숫자 형식 오류
            throw new GeneralException(NotificationErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }
}
