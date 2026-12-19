package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.SubstituteKind;
import java.util.List;

/**
 * 상품 하나가 메뉴의 어떤 재료 칸을 대신하는지 (ai_substitute 한 줄의 판정 부분).
 *
 * @param coveredIngredientIds  대신하는 ai_menu_ingredient.id (화면 순서). 따로 사지 않아도 된다. NONE 이면 빈 목록
 * @param containedIngredientIds 들어 있음: 상품에 들어 있어 없어도 되지만 따로 넣으면 더 채워지는 재료 (화면 순서). 칸을 덮지 않는다
 *                              — 장바구니에 남기고 "빼도 됨" 으로 보인다. coveredIngredientIds 와 겹치지 않는다
 */
public record Substitute(SubstituteKind kind, List<Long> coveredIngredientIds, List<Long> containedIngredientIds) {

    public static Substitute of(SubstituteKind kind, List<Long> coveredIngredientIds) {
        return of(kind, coveredIngredientIds, List.of());
    }

    public static Substitute of(SubstituteKind kind, List<Long> coveredIngredientIds, List<Long> containedIngredientIds) {
        return new Substitute(kind, List.copyOf(coveredIngredientIds), List.copyOf(containedIngredientIds));
    }

    public static Substitute none() {
        return of(SubstituteKind.NONE, List.of());
    }

    public boolean substitutes() {
        return kind != SubstituteKind.NONE;
    }
}
