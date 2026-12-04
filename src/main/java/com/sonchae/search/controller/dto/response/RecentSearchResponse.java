package com.sonchae.search.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;

@Schema(description = "최근 검색어")
public record RecentSearchResponse(
        @Schema(description = "검색어", example = "소시지") String keyword,
        @Schema(description = "마지막으로 검색한 시각 (KST)", example = "2026-12-05T14:30:00") LocalDateTime searchedAt
) {
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    public static RecentSearchResponse from(TypedTuple<String> tuple) {
        long epochMillis = tuple.getScore() == null ? 0L : tuple.getScore().longValue();
        return new RecentSearchResponse(tuple.getValue(),
                LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), KST));
    }
}
