package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DraftCreateRequest(
        @Schema(description = "사용자 요청 문장", example = "오늘 저녁 부대찌개 해 먹을래, 우유 알레르기 있어")
        @NotBlank(message = "요청 문장을 입력해주세요.")
        @Size(max = 300, message = "요청 문장은 300자 이하여야 합니다.")
        String message
) {
}
