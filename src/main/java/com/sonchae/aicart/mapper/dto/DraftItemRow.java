package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.DraftItemKind;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_cart_draft_item 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class DraftItemRow {
    private Long id;
    private Long draftMenuId;
    private Long productId;
    private Integer quantity;
    private DraftItemKind kind;
    private Boolean pinned;

    public static DraftItemRow forInsert(Long draftMenuId, Long productId, int quantity, DraftItemKind kind, boolean pinned) {
        return new DraftItemRow(null, draftMenuId, productId, quantity, kind, pinned);
    }
}
