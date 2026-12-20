package com.sonchae.cart.controller.dto.response;

import com.sonchae.cart.mapper.dto.CartItemAiMenuRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "장바구니 상품을 담아 준 AI 장보기 요리")
public record CartItemAiMenuResponse(
        @Schema(description = "초안 메뉴 id", example = "12") Long draftMenuId,
        @Schema(description = "요리 이름", example = "부대찌개") String menuName
) {
    public static CartItemAiMenuResponse from(CartItemAiMenuRow row) {
        return new CartItemAiMenuResponse(row.draftMenuId(), row.menuName());
    }
}
