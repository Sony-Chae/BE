package com.sonchae.allergen.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "내 식단 설정")
public record UserDietResponse(
        @Schema(description = "다이어트 중 (열량 낮게). 저장한 적 없으면 false", example = "false") boolean lowCalorie
) {
    public static UserDietResponse of(boolean lowCalorie) {
        return new UserDietResponse(lowCalorie);
    }
}
