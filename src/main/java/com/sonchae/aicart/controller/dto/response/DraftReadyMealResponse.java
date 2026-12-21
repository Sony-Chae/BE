package com.sonchae.aicart.controller.dto.response;

import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "이 요리의 완제품 하나. 자동으로 담지 않고, 사용자가 [담기] 를 눌러 재료와 따로 더 담는다 (ADD_READY_MEAL)")
public record DraftReadyMealResponse(
        @Schema(description = "상품 id", example = "6179") Long productId,
        @Schema(description = "상품명", example = "묵은지김치찌개") String name,
        @Schema(description = "정가", example = "8900") Integer price,
        @Schema(description = "실제 판매가 (할인 중이면 할인가)", example = "7900") Integer salePrice,
        @Schema(description = "할인율. 할인 중이 아니면 null", example = "11") Integer discountRate,
        @Schema(description = "이미지 URL") String imageUrl,
        @Schema(description = "용량", example = "500g") String capacity,
        @Schema(description = "이 상품에 들어 있는 이 요리의 재료 (참고용 판정. 이 값으로 재료를 빼지 않는다)", example = "[\"김치\", \"돼지고기\", \"두부\"]")
        List<String> ingredients,
        @Schema(description = "이미 이 초안에 담겼는지", example = "false") boolean inDraft,
        @Schema(description = "100g(ml)당 열량 kcal. 영양성분에서 읽지 못하면 null", example = "183") Integer kcalPer100
) {
    public static DraftReadyMealResponse of(IngredientCandidateRow product, List<String> ingredients, boolean inDraft) {
        return new DraftReadyMealResponse(product.getId(), product.getName(), product.getPrice(), product.getSalePrice(),
                product.getDiscountRate(), product.getImageUrl(), product.getCapacity(), List.copyOf(ingredients), inDraft, product.getKcalPer100());
    }
}
