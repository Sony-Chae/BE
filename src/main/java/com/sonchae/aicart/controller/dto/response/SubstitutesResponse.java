package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.domain.AppliedAllergies;
import com.sonchae.aicart.constants.AllergySource;
import com.sonchae.allergen.domain.Allergen;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "메뉴의 재료를 대신할 수 있는 상품 (완제품·일부). 재고 0·알레르기 포함·알레르기 표시 없음(확인 필요)은 빠져 있다")
public record SubstitutesResponse(
        @Schema(description = "거른 알레르기가 어디서 왔는지. SAVED(내 알레르기) | REQUEST(이번 요청의 allergies)", example = "SAVED")
        AllergySource allergySource,
        @Schema(description = "실제로 거른 알레르기 이름", example = "[\"우유\"]")
        List<String> appliedAllergies,
        @Schema(description = "지원 목록(23종)에 없어 거르지 못한 알레르기 이름", example = "[\"키위\"]")
        List<String> unsupportedAllergies,
        @Schema(description = "표시 의무가 없어 원재료로만 거른 알레르기 이름", example = "[\"참깨\"]")
        List<String> rawOnlyAllergies,
        @Schema(description = "알레르기 표시가 없어 \"확인 필요\" 로 뺀 상품 수 (알레르기가 있을 때만)", example = "3")
        int unconfirmedCount,
        @Schema(description = "완제품: 이 상품으로 이 요리가 된다. 이름 짧은 순")
        List<SubstituteProductResponse> readyMeals,
        @Schema(description = "일부: 재료 두 가지 이상을 대신하는 양념·재료 묶음. 대신하는 재료가 많은 순 → 이름 짧은 순")
        List<SubstituteProductResponse> partials
) {
    public static SubstitutesResponse of(AppliedAllergies allergies, int unconfirmedCount,
                                         List<SubstituteProductResponse> readyMeals, List<SubstituteProductResponse> partials) {
        return new SubstitutesResponse(allergies.source(),
                allergies.resolution().allergens().stream().map(Allergen::getName).toList(),
                allergies.resolution().unsupported(), allergies.resolution().rawOnlyNames(),
                unconfirmedCount, readyMeals, partials);
    }
}
