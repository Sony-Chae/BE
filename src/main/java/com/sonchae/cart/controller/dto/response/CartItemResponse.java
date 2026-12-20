package com.sonchae.cart.controller.dto.response;

import com.sonchae.cart.constants.CartItemStockStatus;
import com.sonchae.cart.mapper.dto.CartItemRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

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

        @Schema(description = "현재 재고. '3개 남음' 같은 문구에 쓴다", example = "5")
        int stockQuantity,

        @Schema(description = "재고 상태. 저장값이 아니라 (현재 재고, 담은 수량)으로 조회 시점에 계산한다.\n\n"
                + "- SOLD_OUT: 재고 0, 주문 불가\n"
                + "- INSUFFICIENT: 재고 < 담은 수량. 수량을 줄이면 주문 가능\n"
                + "- LOW_STOCK: 주문 가능하지만 재고 10개 미만\n"
                + "- SUFFICIENT: 재고 넉넉함\n\n"
                + "표시용 값이다. 조회 직후 재고가 줄면 틀릴 수 있고 최종 판정은 결제 시점에 한다.",
                example = "SUFFICIENT")
        CartItemStockStatus stockStatus,

        @Schema(description = "담아 준 AI 장보기 요리 (먼저 담은 요리부터). 직접 담았으면 빈 목록. 둘 이상이면 여러 요리가 같이 쓰는 상품이라 "
                + "장바구니 화면이 \"공통\" 묶음으로 보여 준다. AI 가 담을 때 이미 있던 상품도 그 요리가 더해진다")
        List<CartItemAiMenuResponse> aiCartMenus
) {
    public static CartItemResponse of(CartItemRow row, List<CartItemAiMenuResponse> aiCartMenus) {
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
                CartItemStockStatus.of(row.stockQuantity(), row.quantity()),
                List.copyOf(aiCartMenus));
    }
}
