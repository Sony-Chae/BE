package com.sonchae.allergen.controller.dto.response;

import com.sonchae.allergen.domain.Allergen;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "알레르기 한 종")
public record AllergenResponse(
        @Schema(description = "알레르기 id", example = "2") Long id,
        @Schema(description = "이름", example = "우유") String name,
        @Schema(description = "상품 표시 의무가 있는지. false 면 원재료로만 거른다 (2028 시행 4종)", example = "true")
        boolean labelRequired
) {
    public static AllergenResponse from(Allergen allergen) {
        return new AllergenResponse(allergen.getId(), allergen.getName(), allergen.isLabelRequired());
    }
}
