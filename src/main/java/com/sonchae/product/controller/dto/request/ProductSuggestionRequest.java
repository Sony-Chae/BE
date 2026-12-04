package com.sonchae.product.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "검색어 자동완성 조건")
public record ProductSuggestionRequest(
        @Schema(description = "입력 중인 검색어", example = "두부", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "keyword 는 필수입니다.")
        @Size(max = 50, message = "keyword 는 50자 이하로 입력해주세요.")
        String keyword
) {
    public ProductSuggestionRequest {
        if (keyword != null) keyword = keyword.strip();
    }
}
