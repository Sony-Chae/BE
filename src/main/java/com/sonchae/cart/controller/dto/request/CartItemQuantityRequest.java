package com.sonchae.cart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "장바구니 수량 변경 요청")
public record CartItemQuantityRequest(

        @Schema(description = "바꿀 최종 수량. 증감이 아니라 항상 최종값을 보낸다. 0 으로 비우려면 DELETE 를 쓴다", example = "3")
        @NotNull(message = "수량은 필수입니다.")
        @Min(value = 1, message = "수량은 1 이상이어야 합니다.")
        Integer quantity
) {
}
