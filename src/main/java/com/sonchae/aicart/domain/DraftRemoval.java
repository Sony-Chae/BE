package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftRemovalReason;

/** 변경 한 번에서 빠진 상품과 그 이유 */
public record DraftRemoval(Long draftMenuId, Long productId, boolean pinned, DraftRemovalReason reason) {

    public static DraftRemoval of(Long draftMenuId, Long productId, boolean pinned, DraftRemovalReason reason) {
        return new DraftRemoval(draftMenuId, productId, pinned, reason);
    }
}
