package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "초안 안의 메뉴: 필요한 재료와 담긴 상품")
public record DraftMenuResponse(
        @Schema(description = "초안 메뉴 id", example = "3") Long draftMenuId,
        @Schema(description = "메뉴 이름", example = "된장찌개") String menuName,
        @Schema(description = "완제품을 쓸 수 있는지. \"직접 요리로\" 면 false", example = "true") boolean readyMealAllowed,
        @Schema(description = "메뉴에 필요한 재료 (화면 순서). 준비 중이면 빈 목록") List<DraftIngredientResponse> ingredients,
        @Schema(description = "담긴 상품") List<DraftItemResponse> items,
        @Schema(description = "덮어야 하는데 담을 상품이 없는 칸", example = "[14]") List<Long> uncoveredSlotIds
) {
    public static DraftMenuResponse of(Long draftMenuId, String menuName, boolean readyMealAllowed,
                                       List<DraftIngredientResponse> ingredients, List<DraftItemResponse> items,
                                       List<Long> uncoveredSlotIds) {
        return new DraftMenuResponse(draftMenuId, menuName, readyMealAllowed, List.copyOf(ingredients), List.copyOf(items),
                List.copyOf(uncoveredSlotIds));
    }
}
