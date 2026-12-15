package com.sonchae.notification.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "알림 설정")
public record NotificationSettingResponse(
        @Schema(description = "알림을 받는지. 바꾼 적 없으면 true", example = "true") boolean enabled
) {
    public static NotificationSettingResponse from(boolean enabled) {
        return new NotificationSettingResponse(enabled);
    }
}
