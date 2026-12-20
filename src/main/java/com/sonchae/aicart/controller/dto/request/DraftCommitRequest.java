package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DraftCommitRequest(
        @Schema(description = "마지막으로 본 초안 버전. 그 사이에 바뀌었으면 409", example = "3")
        @NotNull(message = "버전(version)을 입력해주세요.") Long version
) {
}
