package com.sonchae.aicart.domain;

import java.util.Set;

/**
 * 사용자가 고정한 상품과 그 상품이 덮는 초안 칸.
 *
 * @param slotIds 초안 칸 id
 */
public record PinnedItem(Long productId, Set<Long> slotIds) {

    public static PinnedItem of(Long productId, Set<Long> slotIds) {
        return new PinnedItem(productId, Set.copyOf(slotIds));
    }
}
