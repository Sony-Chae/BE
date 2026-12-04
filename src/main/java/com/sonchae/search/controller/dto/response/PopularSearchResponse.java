package com.sonchae.search.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "인기 검색어 1건")
public record PopularSearchResponse(
        @Schema(description = "순위 (1부터)", example = "1") int rank,
        @Schema(description = "검색어", example = "두부") String keyword
) {
    public static PopularSearchResponse of(int rank, String keyword) {
        return new PopularSearchResponse(rank, keyword);
    }
}
