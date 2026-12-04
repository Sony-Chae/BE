package com.sonchae.cart.mapper.dto;

/**
 * 장바구니 한 줄 — 상품명·정가는 product, 할인은 product_discount, 재고는 stock 에서 조인해 읽는다 (스냅샷이 아니라 현재 값).
 *
 * @param discountRate    할인 중이 아니면 null
 * @param discountedPrice 할인 중이 아니면 null
 * @param unitPrice       실제 적용 단가 (할인가 우선, 없으면 정가)
 */
public record CartItemRow(
        Long cartItemId,
        Long productId,
        String productName,
        String imageUrl,
        int price,
        Integer discountRate,
        Integer discountedPrice,
        int unitPrice,
        int quantity,
        int stockQuantity
) {
}
