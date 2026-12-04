package com.sonchae.cart.mapper.dto;

/** 장바구니 한 줄 — 상품명·단가는 product, 재고는 stock 에서 조인해 읽는다 (스냅샷이 아니라 현재 값). */
public record CartItemRow(
        Long cartItemId,
        Long productId,
        String productName,
        String imageUrl,
        int unitPrice,
        int quantity,
        int stockQuantity
) {
}
