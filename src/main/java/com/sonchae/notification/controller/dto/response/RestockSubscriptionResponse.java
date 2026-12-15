package com.sonchae.notification.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "재입고 알림 신청 상태")
public record RestockSubscriptionResponse(
        @Schema(description = "상품 id", example = "20602") Long productId,
        @Schema(description = "신청했는지. 로그인하지 않았으면 false", example = "true") boolean subscribed
) {
    public static RestockSubscriptionResponse of(Long productId, boolean subscribed) {
        return new RestockSubscriptionResponse(productId, subscribed);
    }
}
