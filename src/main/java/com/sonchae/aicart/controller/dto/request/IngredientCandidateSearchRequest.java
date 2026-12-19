package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "재료 하나의 후보 검색 조건")
public record IngredientCandidateSearchRequest(
        @Schema(description = "소분류 id (101~). 비우면 \"데이터에 없음\" 으로 응답", example = "[302]")
        @Size(max = 10, message = "categoryIds 는 10개 이하로 보내주세요.")
        List<Long> categoryIds,

        @Schema(description = "상품명 검색어. 하나라도 들어 있으면 후보 (공백 무시). 비우면 소분류 전체", example = "[\"햄\", \"스팸\"]")
        @Size(max = 10, message = "keywords 는 10개 이하로 보내주세요.")
        List<@Size(max = 30, message = "검색어는 30자 이하로 입력해주세요.") String> keywords,

        @Schema(description = "사용자 알레르기 이름 (달걀, 우유, 새우 ...)", example = "[\"우유\"]")
        @Size(max = 30, message = "allergies 는 30개 이하로 보내주세요.")
        List<@Size(max = 30, message = "알레르기 이름은 30자 이하로 입력해주세요.") String> allergies,

        @Schema(description = "후보에서 뺄 상품 id", example = "[]")
        @Size(max = 100, message = "excludeProductIds 는 100개 이하로 보내주세요.")
        List<Long> excludeProductIds,

        @Schema(description = "직전 응답의 candidates.nextCursor. 첫 페이지는 비워 둔다. 조건을 바꾸면 비우고 처음부터 다시 요청한다.")
        @Size(max = 200, message = "cursor 형식이 올바르지 않습니다.")
        String cursor,

        @Schema(description = "한 번에 가져올 후보 수 (1~50)", example = "5", defaultValue = "5")
        @Min(value = 1, message = "size 는 1 이상이어야 합니다.")
        @Max(value = 50, message = "size 는 50 이하여야 합니다.")
        Integer size
) {
    public IngredientCandidateSearchRequest {
        if (categoryIds == null) categoryIds = List.of();
        if (keywords == null) keywords = List.of();
        if (allergies == null) allergies = List.of();
        if (excludeProductIds == null) excludeProductIds = List.of();
        if (cursor != null && cursor.isBlank()) cursor = null;
        if (size == null) size = 5;
    }
}
