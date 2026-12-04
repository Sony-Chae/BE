package com.sonchae.cart.mapper.dto;

/**
 * 담기 전 검증에 필요한 값만 한 번에 읽는다.
 * 행이 없으면 그런 상품이 없는 것이고, cartQuantity 는 아직 안 담았으면 0 이다.
 */
public record CartAddTarget(
        int stockQuantity,
        int cartQuantity
) {
    public boolean canAdd(int quantity) {
        return cartQuantity + quantity <= stockQuantity;
    }
}
