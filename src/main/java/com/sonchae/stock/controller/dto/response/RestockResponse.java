package com.sonchae.stock.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "입고 결과")
public record RestockResponse(
        @Schema(description = "상품 id", example = "20602") Long productId,
        @Schema(description = "입고 후 재고", example = "50") int stockQuantity,
        @Schema(description = "재입고 알림을 받은 회원 수. 품절이 아니었으면 0", example = "12") int notifiedCount
) {
    public static RestockResponse of(Long productId, int stockQuantity, int notifiedCount) {
        return new RestockResponse(productId, stockQuantity, notifiedCount);
    }
}
