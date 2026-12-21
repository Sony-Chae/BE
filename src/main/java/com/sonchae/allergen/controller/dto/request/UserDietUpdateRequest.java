package com.sonchae.allergen.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "내 식단 설정 바꾸기")
public record UserDietUpdateRequest(
        @Schema(description = "다이어트 중 (열량 낮게)", example = "true")
        @NotNull(message = "lowCalorie 는 필수입니다.") Boolean lowCalorie
) {
}
