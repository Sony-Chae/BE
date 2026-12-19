package com.sonchae.aicart.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_cart_draft_item_slot 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DraftItemSlotRow {
    private Long draftItemId;
    private Long draftSlotId;

    public static DraftItemSlotRow of(Long draftItemId, Long draftSlotId) {
        return new DraftItemSlotRow(draftItemId, draftSlotId);
    }
}
