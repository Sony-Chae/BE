package com.sonchae.product.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "조건에 맞는 상품 총 개수")
public record ProductCountResponse(
        @Schema(description = "총 개수", example = "177") long totalCount
) {
    public static ProductCountResponse from(long totalCount) {
        return new ProductCountResponse(totalCount);
    }
}
