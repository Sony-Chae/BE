package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 대화로 "결제해줘" 했을 때 보여 줄 금액. 쿠폰 적용 전이고, 실제 결제 금액은 주문서(서버 계산)가 기준이다.
 */
@Schema(description = "결제 안내 (쿠폰 적용 전. 실제 금액은 주문서)")
public record ChatPaymentResponse(
        @Schema(description = "지갑 잔액", example = "12000") int balance,
        @Schema(description = "장바구니 초안 상품 금액 (판매가 × 수량)", example = "22000") int itemsAmount,
        @Schema(description = "배송비", example = "3000") int shippingFee,
        @Schema(description = "필요한 금액 = 상품 금액 + 배송비", example = "25000") int totalAmount,
        @Schema(description = "모자란 금액 (충전할 만큼). 넉넉하면 0", example = "13000") int shortfall
) {
    public static ChatPaymentResponse of(int balance, int itemsAmount, int shippingFee) {
        int total = itemsAmount + shippingFee;
        return new ChatPaymentResponse(balance, itemsAmount, shippingFee, total, Math.max(0, total - balance));
    }
}
