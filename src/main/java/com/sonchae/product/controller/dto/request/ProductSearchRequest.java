package com.sonchae.product.controller.dto.request;

import com.sonchae.product.constants.ProductSort;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "상품 목록 검색 조건")
public record ProductSearchRequest(
        @Schema(description = "카테고리 id. 대분류(1~11)면 하위 소분류 전체, 소분류(101~)면 해당 소분류만", example = "1")
        Long categoryId,

        @Schema(description = "식품 / 축산물", example = "축산물", allowableValues = {"식품", "축산물"})
        @Pattern(regexp = "식품|축산물", message = "productGb 는 식품 또는 축산물만 가능합니다.")
        String productGb,

        @Schema(description = "상품명 검색어", example = "소시지")
        @Size(max = 50, message = "keyword 는 50자 이하로 입력해주세요.")
        String keyword,

        @Schema(description = "정렬", example = "LATEST", defaultValue = "LATEST")
        ProductSort sort,

        @Schema(description = "페이지 번호 (0부터)", example = "0", defaultValue = "0")
        @Min(value = 0, message = "page 는 0 이상이어야 합니다.")
        Integer page,

        @Schema(description = "페이지 크기 (1~100)", example = "20", defaultValue = "20")
        @Min(value = 1, message = "size 는 1 이상이어야 합니다.")
        @Max(value = 100, message = "size 는 100 이하여야 합니다.")
        Integer size
) {
    public ProductSearchRequest {
        if (sort == null) sort = ProductSort.LATEST;
        if (page == null) page = 0;
        if (size == null) size = 20;
        if (keyword != null && keyword.isBlank()) keyword = null;
    }
}
