package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.domain.MenuIngredient;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "메뉴의 재료 목록")
public record MenuIngredientsResponse(
        @Schema(description = "메뉴 이름 (처음 요청한 그대로)", example = "부대찌개")
        String menu,
        @Schema(description = "재료. LLM 이 낸 순서")
        List<MenuIngredientResponse> ingredients
) {
    public static MenuIngredientsResponse from(List<MenuIngredient> ingredients) {
        return new MenuIngredientsResponse(ingredients.getFirst().menuName(),
                ingredients.stream().map(MenuIngredientResponse::from).toList());
    }
}
