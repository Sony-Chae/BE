package com.sonchae.order.mapper.dto;

/**
 * 주문 상품 한 줄. 상품명·정가·단가는 주문 시점 스냅샷(order_item)이고,
 * 이미지만 product 와 조인해 현재 값을 읽는다 (이미지 변동은 과거 주문 금액에 영향이 없다).
 */
public record OrderItemRow(
        Long productId,
        String productName,
        String imageUrl,
        int originalPrice,
        int unitPrice,
        int quantity,
        int discountAmount,
        Long couponHistoryId
) {
}
