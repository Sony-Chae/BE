package com.sonchae.cart.controller.dto.response;

import com.sonchae.cart.mapper.dto.CartItemRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "장바구니 상품")
public record CartItemResponse(

        @Schema(description = "장바구니 항목 id. 수량 변경·삭제에 쓴다", example = "1")
        Long cartItemId,

        @Schema(description = "상품 id", example = "1")
        Long productId,

        @Schema(description = "상품명", example = "서울우유 1L")
        String productName,

        @Schema(description = "상품 이미지") String imageUrl,

        @Schema(description = "정가", example = "3200")
        int price,

        @Schema(description = "할인율(%). 할인 중이 아니면 null", example = "10")
        Integer discountRate,

        @Schema(description = "할인가 (10원 단위 반올림). 할인 중이 아니면 null", example = "2880")
        Integer discountedPrice,

        @Schema(description = "실제 적용 단가 = 할인 중이면 할인가, 아니면 정가", example = "2880")
        int unitPrice,

        @Schema(description = "수량", example = "2")
        int quantity,

        @Schema(description = "줄 합계 = 적용 단가 × 수량", example = "5760")
        int lineAmount,

        @Schema(description = "줄 정가 합계 = 정가 × 수량", example = "6400")
        int lineListAmount,

        @Schema(description = "현재 재고. 결제 시점에 다시 검증한다", example = "5")
        int stockQuantity,

        @Schema(description = "재고가 담은 수량보다 적으면 true. 이 상태로 주문서를 만들면 409", example = "false")
        boolean outOfStock
) {
    public static CartItemResponse from(CartItemRow row) {
        return new CartItemResponse(
                row.cartItemId(),
                row.productId(),
                row.productName(),
                row.imageUrl(),
                row.price(),
                row.discountRate(),
                row.discountedPrice(),
                row.unitPrice(),
                row.quantity(),
                row.unitPrice() * row.quantity(),
                row.price() * row.quantity(),
                row.stockQuantity(),
                row.stockQuantity() < row.quantity());
    }
}
