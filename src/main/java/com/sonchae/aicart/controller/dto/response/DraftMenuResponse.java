package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "초안 안의 메뉴: 필요한 재료와 담긴 상품")
public record DraftMenuResponse(
        @Schema(description = "초안 메뉴 id", example = "3") Long draftMenuId,
        @Schema(description = "메뉴 이름", example = "된장찌개") String menuName,
        @Schema(description = "예전 값 (완제품 자동 담기). 지금은 완제품을 자동으로 담지 않아 화면에서 쓰지 않는다", example = "true") boolean readyMealAllowed,
        @Schema(description = "메뉴에 필요한 재료 (화면 순서). 준비 중이면 빈 목록") List<DraftIngredientResponse> ingredients,
        @Schema(description = "담긴 상품") List<DraftItemResponse> items,
        @Schema(description = "덮어야 하는데 담을 상품이 없는 칸", example = "[14]") List<Long> uncoveredSlotIds,
        @Schema(description = "uncoveredSlotIds 의 칸마다 못 담은 이유. 화면은 상품이 없으면 못 찾은 재료, 알레르기·표시 없음·품절이면 뺀 재료로 나눈다")
        List<DraftMissingSlotResponse> missingSlots,
        @Schema(description = "이 요리의 쓸 수 있는 완제품 (재고·알레르기 통과, 빼 달라고 한 재료가 든 것은 제외). 자동으로 담지 않는다. "
                + "비어 있으면 [완제품 보기] 를 그리지 않는다") List<DraftReadyMealResponse> readyMeals
) {
    public static DraftMenuResponse of(Long draftMenuId, String menuName, boolean readyMealAllowed,
                                       List<DraftIngredientResponse> ingredients, List<DraftItemResponse> items,
                                       List<Long> uncoveredSlotIds, List<DraftMissingSlotResponse> missingSlots,
                                       List<DraftReadyMealResponse> readyMeals) {
        return new DraftMenuResponse(draftMenuId, menuName, readyMealAllowed, List.copyOf(ingredients), List.copyOf(items),
                List.copyOf(uncoveredSlotIds), List.copyOf(missingSlots), List.copyOf(readyMeals));
    }
}
