package com.sonchae.cart.mapper.dto;

/**
 * 장바구니 상품을 담아 준 AI 장보기 요리 한 건 (cart_item_ai_menu + ai_cart_draft_menu).
 *
 * @param cartItemId  장바구니 상품
 * @param draftMenuId 초안 메뉴
 * @param menuName    요리 이름
 */
public record CartItemAiMenuRow(Long cartItemId, Long draftMenuId, String menuName) {
}
