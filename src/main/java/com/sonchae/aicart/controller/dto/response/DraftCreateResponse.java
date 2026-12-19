package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "초안 만들기 결과: 초안 + 요청 문장 해석")
public record DraftCreateResponse(
        @Schema(description = "만든 초안. 처음 보는 메뉴면 PREPARING 이고 끝나면 알림이 간다") DraftResponse draft,
        @Schema(description = "요청 문장에서 찾은 알레르기 id. 적용하지 않고 선택 화면에 미리 체크만 한다 (적용은 변경 요청의 SET_ALLERGIES)",
                example = "[5]") List<Long> suggestedAllergenIds,
        @Schema(description = "23종에 없어 거를 수 없는 알레르기 이름. 사용자에게 그대로 알린다", example = "[\"키위\"]")
        List<String> unsupportedAllergies
) {
    public static DraftCreateResponse of(DraftResponse draft, List<Long> suggestedAllergenIds, List<String> unsupportedAllergies) {
        return new DraftCreateResponse(draft, List.copyOf(suggestedAllergenIds), List.copyOf(unsupportedAllergies));
    }
}
