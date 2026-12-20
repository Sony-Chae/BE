package com.sonchae.aicart.mapper.dto;

/**
 * 내역 초안의 담긴 상품 수와 금액 (지금 판매가 × 수량. 표시용).
 *
 * @param itemCount 담긴 상품 줄 수 (메뉴 둘이 같은 상품이면 두 줄)
 */
public record DraftHistoryAmountRow(Long draftId, int itemCount, long amount) {
}
