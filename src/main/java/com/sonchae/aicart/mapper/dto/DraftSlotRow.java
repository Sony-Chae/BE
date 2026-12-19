package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.SlotState;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_cart_draft_slot 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DraftSlotRow {
    private Long id;
    private Long draftMenuId;
    private Long menuIngredientId;
    private String ingredient;
    private Integer seq;
    private Boolean optional;
    private Boolean basic;
    private SlotState state;

    public static DraftSlotRow forInsert(Long draftMenuId, Long menuIngredientId, String ingredient, int seq,
                                         boolean optional, boolean basic, SlotState state) {
        return new DraftSlotRow(null, draftMenuId, menuIngredientId, ingredient, seq, optional, basic, state);
    }
}
