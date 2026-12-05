package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.ProductSuggestionRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "검색어 자동완성 항목")
public record ProductSuggestionResponse(
        @Schema(description = "상품명 (선택하면 이 값으로 GET /api/products?keyword= 검색)", example = "두부조림")
        String name,
        @Schema(description = "소분류 카테고리 id", example = "405") Long categoryId,
        @Schema(description = "소분류 카테고리명", example = "즉석·냉동 간편식") String categoryName
) {
    public static ProductSuggestionResponse from(ProductSuggestionRow row) {
        return new ProductSuggestionResponse(row.getName(), row.getCategoryId(), row.getCategoryName());
    }
}
