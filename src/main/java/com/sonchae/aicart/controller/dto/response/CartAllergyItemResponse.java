package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.cart.mapper.dto.CartItemAllergyRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "장바구니 상품 하나의 알레르기 판정")
public record CartAllergyItemResponse(
        @Schema(example = "21") Long cartItemId,
        @Schema(example = "3423") Long productId,
        @Schema(example = "진한부대찌개") String productName,
        @Schema(description = "PRESENT (내 알레르기가 들어 있음) | ABSENT (표시가 있고 걸리지 않음) | UNCONFIRMED (알레르기 표시가 없어 확인 필요)",
                example = "PRESENT")
        AllergyVerdict verdict,
        @Schema(description = "걸린 알레르기와 근거. PRESENT 일 때만 있다") List<CartAllergyMatchResponse> matches
) {
    public static CartAllergyItemResponse of(CartItemAllergyRow row, AllergyVerdict verdict, List<CartAllergyMatchResponse> matches) {
        return new CartAllergyItemResponse(row.cartItemId(), row.productId(), row.productName(), verdict, List.copyOf(matches));
    }
}
