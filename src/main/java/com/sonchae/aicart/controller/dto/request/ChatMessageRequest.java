package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChatMessageRequest(
        @Schema(description = "마지막으로 본 초안 버전. 장바구니를 바꿀 때 그 사이에 바뀌었으면 409", example = "3")
        @NotNull(message = "버전(version)을 입력해주세요.") Long version,
        @Schema(description = "사용자 말", example = "완제품으로 해줘")
        @NotBlank(message = "메시지(message)를 입력해주세요.")
        @Size(max = 300, message = "메시지는 300자까지입니다.") String message
) {
}
