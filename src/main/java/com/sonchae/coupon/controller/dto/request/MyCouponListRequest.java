package com.sonchae.coupon.controller.dto.request;

import com.sonchae.coupon.constants.MyCouponStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@Schema(description = "내 쿠폰 목록(무한스크롤) 조건")
public record MyCouponListRequest(

        @Schema(description = "상태 필터. 비우면 전체. 결제 화면에서는 AVAILABLE", example = "AVAILABLE")
        MyCouponStatus status,

        @Schema(description = "직전 응답의 nextCursor. 첫 페이지는 비워 둔다")
        @Size(max = 200, message = "cursor 형식이 올바르지 않습니다.")
        String cursor,

        @Schema(description = "한 번에 가져올 개수 (1~50)", example = "20", defaultValue = "20")
        @Min(value = 1, message = "size 는 1 이상이어야 합니다.")
        @Max(value = 50, message = "size 는 50 이하여야 합니다.")
        Integer size
) {
    public MyCouponListRequest {
        if (size == null) size = 20;
        if (cursor != null && cursor.isBlank()) cursor = null;
    }
}
