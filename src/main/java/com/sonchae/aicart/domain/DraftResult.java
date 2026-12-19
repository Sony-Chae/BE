package com.sonchae.aicart.domain;

import java.util.List;

/**
 * 변경을 적용하고 다시 계산한 결과.
 *
 * @param removedPinnedProductIds 알레르기·품절로 빠진 고정 상품 (사용자에게 알린다)
 */
public record DraftResult(DraftView view, List<Long> removedPinnedProductIds) {

    public static DraftResult of(DraftView view, List<Long> removedPinnedProductIds) {
        return new DraftResult(view, List.copyOf(removedPinnedProductIds));
    }
}
