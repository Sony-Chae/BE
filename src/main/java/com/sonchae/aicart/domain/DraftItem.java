package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftItemKind;
import java.util.List;

/**
 * 초안에 담긴 상품 (ai_cart_draft_item + 덮는 칸).
 *
 * @param slotIds 덮는 초안 칸 id
 */
public record DraftItem(Long productId, DraftItemKind kind, boolean pinned, int quantity, List<Long> slotIds) {

    public static DraftItem of(Long productId, DraftItemKind kind, boolean pinned, int quantity, List<Long> slotIds) {
        return new DraftItem(productId, kind, pinned, quantity, List.copyOf(slotIds));
    }
}
