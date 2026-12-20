package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftRemovalReason;

import java.util.List;
import java.util.Set;

/**
 * 변경을 적용하고 다시 계산한 결과.
 *
 * @param removals        이번 변경에서 빠진 상품과 이유 (사용자에게 알린다)
 * @param addedProductIds 이번 변경에서 새로 담긴 상품
 */
public record DraftResult(DraftView view, List<DraftRemoval> removals, List<Long> addedProductIds) {

    private static final Set<DraftRemovalReason> UNAVAILABLE = Set.of(DraftRemovalReason.ALLERGY, DraftRemovalReason.UNCONFIRMED,
            DraftRemovalReason.OUT_OF_STOCK);

    public static DraftResult of(DraftView view, List<DraftRemoval> removals, List<Long> addedProductIds) {
        return new DraftResult(view, List.copyOf(removals), List.copyOf(addedProductIds));
    }

    /** 알레르기·표시 없음·품절로 빠진 고정 상품 */
    public List<Long> removedPinnedProductIds() {
        return removals.stream().filter(r -> r.pinned() && UNAVAILABLE.contains(r.reason())).map(DraftRemoval::productId).toList();
    }
}
