package com.sonchae.aicart.controller.dto.response;

import com.sonchae.allergen.constants.AllergenSource;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "상품에서 걸린 내 알레르기 하나와 근거")
public record CartAllergyMatchResponse(
        @Schema(description = "알레르기 이름", example = "우유") String allergen,
        @Schema(description = "LABEL (알레르기 표시에 적혀 있음) | RAW (표시엔 없고 원재료에 있음)", example = "LABEL") AllergenSource source,
        @Schema(description = "걸린 낱말", example = "우유") String keyword
) {
    public static CartAllergyMatchResponse of(String allergen, AllergenSource source, String keyword) {
        return new CartAllergyMatchResponse(allergen, source, keyword);
    }
}
