package com.sonchae.stock.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "입고 요청")
public record RestockRequest(
        @Schema(description = "들어온 수량. 지금 재고에 더해진다", example = "50")
        @NotNull(message = "quantity 는 필수입니다.")
        @Min(value = 1, message = "quantity 는 1 이상이어야 합니다.")
        @Max(value = 100_000, message = "quantity 는 100,000 이하여야 합니다.")
        Integer quantity
) {
}
