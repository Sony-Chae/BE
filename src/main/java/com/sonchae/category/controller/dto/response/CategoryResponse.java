package com.sonchae.category.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "대분류 (children 에 소분류 목록)")
public record CategoryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "과자·간식") String name,
        @Schema(description = "하위 소분류 상품 수 합계", example = "2966") long productCount,
        List<SubCategoryResponse> children
) {
}
