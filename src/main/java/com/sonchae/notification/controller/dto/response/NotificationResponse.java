package com.sonchae.notification.controller.dto.response;

import com.sonchae.notification.constants.NotificationType;
import com.sonchae.notification.domain.Notification;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "알림. 목록과 실시간 전달(SSE)이 같은 형태다")
public record NotificationResponse(
        @Schema(example = "1") Long notificationId,
        @Schema(description = "알림 종류. RESTOCK(재입고)", example = "RESTOCK") NotificationType type,
        @Schema(example = "재입고 알림") String title,
        @Schema(example = "'두부' 상품이 다시 들어왔어요.") String message,
        @Schema(description = "눌렀을 때 갈 대상 id. RESTOCK 이면 상품 id", example = "20602") Long targetId,
        @Schema(description = "읽었는지", example = "false") boolean read,
        @Schema(description = "받은 시각 (KST)", example = "2026-12-15T23:50:00") LocalDateTime createdAt
) {
    public static NotificationResponse from(Notification notification) {
        return new NotificationResponse(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getMessage(), notification.getTargetId(), notification.isRead(), notification.getCreatedAt());
    }
}
