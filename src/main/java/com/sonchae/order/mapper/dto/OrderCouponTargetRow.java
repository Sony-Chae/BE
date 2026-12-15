package com.sonchae.order.mapper.dto;

/**
 * 쿠폰을 붙일 주문 상품 한 줄.
 *
 * @param lineAmount      적용 단가 × 수량. 쿠폰 할인의 기준 금액
 * @param topCategoryId   상품의 대분류. 카테고리 쿠폰의 대상 판정에 쓴다
 * @param couponHistoryId 지금 적용된 쿠폰. 없으면 null
 */
public record OrderCouponTargetRow(
        Long productId,
        String productName,
        int lineAmount,
        Long topCategoryId,
        Long couponHistoryId
) {
}
