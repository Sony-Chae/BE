package com.sonchae.cart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "장바구니 담기 요청")
public record CartItemAddRequest(

        @Schema(description = "상품 id", example = "1")
        @NotNull(message = "상품 id 는 필수입니다.")
        Long productId,

        @Schema(description = "담을 수량. 이미 담은 상품이면 기존 수량에 더해진다", example = "2")
        @NotNull(message = "수량은 필수입니다.")
        @Min(value = 1, message = "수량은 1 이상이어야 합니다.")
        Integer quantity
) {
}
