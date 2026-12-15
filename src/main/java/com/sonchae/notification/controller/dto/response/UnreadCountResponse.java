package com.sonchae.notification.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "안 읽은 알림 수")
public record UnreadCountResponse(
        @Schema(example = "3") int unreadCount
) {
    public static UnreadCountResponse from(int unreadCount) {
        return new UnreadCountResponse(unreadCount);
    }
}
