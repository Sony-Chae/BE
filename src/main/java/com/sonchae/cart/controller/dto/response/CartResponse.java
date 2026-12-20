package com.sonchae.cart.controller.dto.response;

import com.sonchae.cart.mapper.dto.CartItemAiMenuRow;
import com.sonchae.cart.mapper.dto.CartItemRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 장바구니 전체. 합계는 상품 금액(상품 할인 반영)만이고 배송비·쿠폰 할인은 주문서에서 계산한다
 * (장바구니는 아직 어떤 쿠폰을 쓸지 모르는 단계다).
 */
@Schema(description = "장바구니")
public record CartResponse(

        @Schema(description = "담은 상품 목록. 최근에 담은 것이 먼저")
        List<CartItemResponse> items,

        @Schema(description = "담은 항목 수", example = "2")
        int itemCount,

        @Schema(description = "정가 합계", example = "12000")
        int listAmount,

        @Schema(description = "상품 할인 합계 = 정가 합계 - 상품 금액 합계", example = "400")
        int productDiscountAmount,

        @Schema(description = "상품 금액 합계 (상품 할인 반영). 배송비·쿠폰 할인 전", example = "11600")
        int itemsAmount
) {
    /** 장바구니 상품과 상품마다 담아 준 AI 장보기 요리 */
    public static CartResponse of(List<CartItemRow> rows, List<CartItemAiMenuRow> aiMenus) {
        Map<Long, List<CartItemAiMenuResponse>> menusByItem = aiMenus.stream().collect(Collectors.groupingBy(CartItemAiMenuRow::cartItemId,
                Collectors.mapping(CartItemAiMenuResponse::from, Collectors.toList())));
        List<CartItemResponse> items = rows.stream()
                .map(row -> CartItemResponse.of(row, menusByItem.getOrDefault(row.cartItemId(), List.of())))
                .toList();
        int listAmount = items.stream().mapToInt(CartItemResponse::lineListAmount).sum();
        int itemsAmount = items.stream().mapToInt(CartItemResponse::lineAmount).sum();
        return new CartResponse(items, items.size(), listAmount, listAmount - itemsAmount, itemsAmount);
    }
}
