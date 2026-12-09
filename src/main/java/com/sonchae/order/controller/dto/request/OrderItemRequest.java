package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "주문할 상품")
public record OrderItemRequest(

        @Schema(description = "상품 id", example = "1")
        @NotNull(message = "상품 id 는 필수입니다.")
        Long productId,

        @Schema(description = "주문 수량", example = "2")
        @NotNull(message = "수량은 필수입니다.")
        @Min(value = 1, message = "수량은 1 이상이어야 합니다.")
        Integer quantity
) {
}
