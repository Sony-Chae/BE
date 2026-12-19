package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.AllergySource;
import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.global.common.CursorResponse;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "재료 하나의 후보 검색 결과")
public record IngredientCandidatesResponse(
        @Schema(description = "AVAILABLE | NOT_IN_CATALOG(데이터에 없음) | NO_FIT(이 요리에 맞다고 판정된 상품 없음) | OUT_OF_STOCK(전부 재고 0) | "
                + "ALL_EXCLUDED_BY_ALLERGY(전부 알레르기 포함) | NEEDS_CONFIRMATION(남은 게 전부 확인 필요) | "
                + "ALL_EXCLUDED_BY_REQUEST(excludeProductIds 로 전부 빠짐)",
                example = "AVAILABLE")
        CandidateStatus status,
        @Schema(description = "거른 알레르기가 어디서 왔는지. SAVED(내 알레르기) | REQUEST(이번 요청의 allergies)", example = "SAVED")
        AllergySource allergySource,
        @Schema(description = "실제로 거른 알레르기 이름 (화면의 \"적용한 건강 조건\")", example = "[\"우유\", \"게\", \"새우\"]")
        List<String> appliedAllergies,
        @Schema(description = "지원 목록(23종)에 없어 거르지 못한 알레르기 이름", example = "[\"키위\"]")
        List<String> unsupportedAllergies,
        @Schema(description = "표시 의무가 없어 원재료로만 거른 알레르기 이름 (2028 시행 4종)", example = "[\"참깨\"]")
        List<String> rawOnlyAllergies,
        @Schema(description = "알레르기 표시가 없어 \"확인 필요\" 로 뺀 상품 수 (알레르기를 보냈을 때만)", example = "12")
        int unconfirmedCount,
        @Schema(description = "후보. 첫 페이지 맨 앞이 추천 상품")
        CursorResponse<IngredientCandidateResponse> candidates
) {
    public static IngredientCandidatesResponse of(CandidateStatus status, AllergySource allergySource,
                                                  Resolution allergies, int unconfirmedCount,
                                                  CursorResponse<IngredientCandidateResponse> candidates) {
        return new IngredientCandidatesResponse(status, allergySource,
                allergies.allergens().stream().map(Allergen::getName).toList(), allergies.unsupported(),
                allergies.rawOnlyNames(), unconfirmedCount, candidates);
    }
}
