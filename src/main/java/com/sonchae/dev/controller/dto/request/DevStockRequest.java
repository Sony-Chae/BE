package com.sonchae.dev.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "실험용 재고 세팅 요청")
public record DevStockRequest(

        @Schema(description = "재고를 바꿀 상품 id 목록. 생략하면 전체 상품", example = "[1, 2, 3]")
        List<Long> productIds,

        @Schema(description = "설정할 재고 수량", example = "1")
        @NotNull(message = "quantity 는 필수입니다.")
        @Min(value = 0, message = "quantity 는 0 이상이어야 합니다.")
        @Max(value = 1_000_000, message = "quantity 는 1000000 이하여야 합니다.")
        Integer quantity
) {
}
