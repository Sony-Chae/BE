package com.sonchae.cart.mapper.dto;

/**
 * 장바구니 알레르기 검사 재료: 상품 이름과 알레르기 표시·원재료.
 *
 * @param allergy      상품의 알레르기 표시 (product.allergy). 없으면 null
 * @param rawMaterials 원재료 글 (product.raw_materials)
 */
public record CartItemAllergyRow(Long cartItemId, Long productId, String productName, String allergy, String rawMaterials) {
}
