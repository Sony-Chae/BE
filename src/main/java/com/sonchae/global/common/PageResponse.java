package com.sonchae.global.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "페이지 응답")
public record PageResponse<T>(
        List<T> content,
        @Schema(description = "현재 페이지 (0부터 시작)", example = "0") int page,
        @Schema(description = "페이지 크기", example = "20") int size,
        @Schema(description = "전체 건수", example = "14602") long totalElements,
        @Schema(description = "전체 페이지 수", example = "731") int totalPages,
        @Schema(description = "다음 페이지 존재 여부") boolean hasNext
) {
    public static <T> PageResponse<T> of(List<T> content, int page, int size, long totalElements) {
        int totalPages = (int) ((totalElements + size - 1) / size);
        return new PageResponse<>(content, page, size, totalElements, totalPages, page + 1 < totalPages);
    }
}
