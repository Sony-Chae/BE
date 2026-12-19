package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/** 초안 상품 중 장바구니에 이미 있는 것. 409 (AICART409-CART_CONFLICT) 응답의 details 에 담긴다 */
@Schema(description = "장바구니에 이미 있는 초안 상품")
public record CartConflictItem(
        @Schema(description = "상품 id", example = "5120") Long productId,
        @Schema(description = "상품명", example = "부대찌개모듬햄") String productName,
        @Schema(description = "지금 장바구니 수량", example = "1") int cartQuantity,
        @Schema(description = "초안 수량", example = "1") int draftQuantity
) {
    public static CartConflictItem of(Long productId, String productName, int cartQuantity, int draftQuantity) {
        return new CartConflictItem(productId, productName, cartQuantity, draftQuantity);
    }
}
