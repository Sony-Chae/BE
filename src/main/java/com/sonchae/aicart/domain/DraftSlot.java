package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.SlotState;

/**
 * 초안 칸 하나 (ai_cart_draft_slot).
 *
 * @param id               초안 칸 id. 칸 채우기는 이 id 로 덮는다
 * @param menuIngredientId 복사해 온 판정 칸 id (ai_menu_ingredient.id). 판정을 이을 때만 쓴다. 없으면 null
 */
public record DraftSlot(Long id, Long menuIngredientId, SlotState state) {

    public static DraftSlot of(Long id, Long menuIngredientId, SlotState state) {
        return new DraftSlot(id, menuIngredientId, state);
    }
}
