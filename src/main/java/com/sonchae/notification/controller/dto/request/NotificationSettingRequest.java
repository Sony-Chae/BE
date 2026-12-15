package com.sonchae.notification.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "알림 설정 변경")
public record NotificationSettingRequest(
        @Schema(description = "true 면 알림 받기, false 면 끄기", example = "false")
        @NotNull(message = "enabled 는 필수입니다.")
        Boolean enabled
) {
}
