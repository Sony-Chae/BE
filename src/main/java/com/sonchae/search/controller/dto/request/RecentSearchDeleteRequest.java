package com.sonchae.search.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "최근 검색어 1개 삭제")
public record RecentSearchDeleteRequest(
        @Schema(description = "지울 검색어 (조회 응답의 keyword 그대로)", example = "소시지", requiredMode = Schema.RequiredMode.REQUIRED)
        @NotBlank(message = "keyword 는 필수입니다.")
        @Size(max = 50, message = "keyword 는 50자 이하로 입력해주세요.")
        String keyword
) {
}
