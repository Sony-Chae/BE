package com.sonchae.global.common;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "커서 기반(무한스크롤) 페이지 응답")
public record CursorResponse<T>(
        List<T> content,
        @Schema(description = "다음 페이지 요청 시 cursor 로 그대로 넘길 값. 마지막 페이지면 null",
                example = "TEFURVNUOjIwNjAyOg")
        String nextCursor,
        @Schema(description = "다음 페이지 존재 여부") boolean hasNext
) {
    public static <T> CursorResponse<T> of(List<T> content, String nextCursor) {
        return new CursorResponse<>(content, nextCursor, nextCursor != null);
    }
}
