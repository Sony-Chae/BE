package com.sonchae.search.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;

@Schema(description = "인기 검색어 순위")
public record PopularSearchesResponse(
        @Schema(description = "검색 수 순 최대 10개. 집계 전이거나 최근 24시간 검색이 없으면 빈 배열")
        List<PopularSearchResponse> keywords,
        @Schema(description = "순위를 계산한 시각 (KST, 5분마다 갱신). 아직 계산 전이면 null", example = "2026-12-05T14:30:00")
        LocalDateTime updatedAt
) {
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    /** @param ranking 검색 수 내림차순 */
    public static PopularSearchesResponse of(List<TypedTuple<String>> ranking, Long updatedAtMillis) {
        List<PopularSearchResponse> keywords = IntStream.range(0, ranking.size())
                .mapToObj(i -> PopularSearchResponse.of(i + 1, ranking.get(i).getValue()))
                .toList();
        LocalDateTime updatedAt = updatedAtMillis == null ? null
                : LocalDateTime.ofInstant(Instant.ofEpochMilli(updatedAtMillis), KST);
        return new PopularSearchesResponse(keywords, updatedAt);
    }
}
