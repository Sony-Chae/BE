package com.sonchae.allergen.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "내 알레르기 바꾸기. 보낸 목록이 새 목록이 된다 (빈 배열이면 모두 해제)")
public record UserAllergensUpdateRequest(
        @Schema(description = "알레르기 id (GET /api/allergens 의 id). 중복은 하나로 본다", example = "[2, 8, 9]")
        @NotNull(message = "allergenIds 는 필수입니다. 모두 해제하려면 빈 배열을 보내세요.")
        List<@NotNull Long> allergenIds
) {
}
