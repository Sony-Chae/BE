package com.sonchae.product.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Schema(description = "상품 개수 조회 조건 (목록 조회와 같은 필터)")
public record ProductCountRequest(
        @Schema(description = "카테고리 id. 대분류(1~11)면 하위 소분류 전체, 소분류(101~)면 해당 소분류만", example = "1")
        Long categoryId,

        @Schema(description = "식품 / 축산물", example = "축산물", allowableValues = {"식품", "축산물"})
        @Pattern(regexp = "식품|축산물", message = "productGb 는 식품 또는 축산물만 가능합니다.")
        String productGb,

        @Schema(description = "상품명 검색어", example = "소시지")
        @Size(max = 50, message = "keyword 는 50자 이하로 입력해주세요.")
        String keyword,

        @Schema(description = "품절 상품 포함 여부. 기본 false (재고 있는 상품만)", example = "false", defaultValue = "false")
        Boolean includeSoldOut,

        @Schema(description = "할인 중인 상품만 조회", example = "false", defaultValue = "false")
        Boolean discountOnly
) {
    public ProductCountRequest {
        if (keyword != null && keyword.isBlank()) keyword = null;
        if (includeSoldOut == null) includeSoldOut = false;
        if (discountOnly == null) discountOnly = false;
    }
}
