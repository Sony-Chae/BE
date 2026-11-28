package com.sonchae.category.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "카테고리 (대분류는 children 에 소분류 목록, 소분류는 children 이 빈 배열)")
public record CategoryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "과자·간식") String name,
        @Schema(description = "1=대분류, 2=소분류", example = "1") int depth,
        @Schema(description = "해당 카테고리(하위 포함) 상품 수", example = "2966") long productCount,
        List<CategoryResponse> children
) {
}
