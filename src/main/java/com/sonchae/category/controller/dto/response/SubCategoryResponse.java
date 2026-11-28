package com.sonchae.category.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "소분류")
public record SubCategoryResponse(
        @Schema(example = "101") Long id,
        @Schema(example = "과자·쿠키") String name,
        @Schema(description = "상품 수", example = "1436") long productCount
) {
}
