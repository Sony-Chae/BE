package com.sonchae.allergen.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 알레르기")
public record UserAllergensResponse(
        @Schema(description = "저장한 알레르기 (id 순). 비어 있으면 알레르기 없음") List<AllergenResponse> allergens
) {
    public static UserAllergensResponse from(List<AllergenResponse> allergens) {
        return new UserAllergensResponse(allergens);
    }
}
