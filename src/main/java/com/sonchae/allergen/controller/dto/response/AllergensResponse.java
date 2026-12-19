package com.sonchae.allergen.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "알레르기 선택 화면 목록")
public record AllergensResponse(
        @Schema(description = "고를 수 있는 알레르기 (id 순)") List<AllergenResponse> allergens,
        @Schema(description = "묶음 선택") List<AllergenGroupResponse> groups
) {
    public static AllergensResponse of(List<AllergenResponse> allergens, List<AllergenGroupResponse> groups) {
        return new AllergensResponse(allergens, groups);
    }
}
