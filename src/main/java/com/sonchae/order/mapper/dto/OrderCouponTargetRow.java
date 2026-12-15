package com.sonchae.order.mapper.dto;

/**
 * 쿠폰 할인을 계산할 주문 상품 한 줄.
 *
 * @param lineAmount      적용 단가 × 수량. 최소 금액 판정과 할인 안분의 기준
 * @param topCategoryId   상품의 대분류. 카테고리 쿠폰의 대상 판정에 쓴다
 * @param couponHistoryId 지금 적용된 쿠폰. 없으면 null
 */
public record OrderCouponTargetRow(
        Long productId,
        int lineAmount,
        Long topCategoryId,
        Long couponHistoryId
) {
}
