package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.domain.MenuIngredient;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "메뉴 재료 하나")
public record MenuIngredientResponse(
        @Schema(description = "메뉴 재료 id. 후보 조회에 쓴다", example = "12")
        Long id,
        @Schema(description = "재료 이름", example = "햄")
        String ingredient,
        @Schema(description = "취향 재료 (추가 토핑·사리). 기본 장바구니에서 뺄 수 있다", example = "false")
        boolean optional,
        @Schema(description = "기본 조미료 (소금·설탕·식용유 …). 처음엔 담지 않고 \"집에 있나요?\" 체크로 더한다", example = "false")
        boolean basic,
        @Schema(description = "찾을 단서가 있는지. false 면 후보 조회 없이 \"없음\" 으로 보여준다. true 여도 후보 조회가 NOT_IN_CATALOG 일 수 있다", example = "true")
        boolean sold
) {
    public static MenuIngredientResponse from(MenuIngredient ingredient) {
        return new MenuIngredientResponse(ingredient.id(), ingredient.ingredient(), ingredient.optional(), ingredient.basic(),
                ingredient.isSold());
    }
}
