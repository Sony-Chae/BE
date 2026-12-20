package com.sonchae.aicart.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "내 장바구니 알레르기 검사 결과")
public record CartAllergyCheckResponse(
        @Schema(description = "검사 기준: 내가 저장한 알레르기 이름. 비어 있으면 검사하지 않았다 (items 의 판정은 모두 ABSENT)",
                example = "[\"우유\"]")
        List<String> allergens,
        @Schema(description = "장바구니 상품마다 판정 (장바구니 순서: 최근 담은 것 먼저)") List<CartAllergyItemResponse> items
) {
    public static CartAllergyCheckResponse of(List<String> allergens, List<CartAllergyItemResponse> items) {
        return new CartAllergyCheckResponse(List.copyOf(allergens), List.copyOf(items));
    }
}
