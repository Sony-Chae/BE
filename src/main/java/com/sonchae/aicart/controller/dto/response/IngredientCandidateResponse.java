package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.domain.RankedCandidate;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "재료 후보 상품")
public record IngredientCandidateResponse(
        @Schema(description = "상품 id", example = "3448") Long productId,
        @Schema(description = "상품명", example = "스팸 클래식") String name,
        @Schema(description = "정가", example = "4500") Integer price,
        @Schema(description = "실제 판매가 (할인 중이면 할인가)", example = "4050") Integer salePrice,
        @Schema(description = "할인율. 할인 중이 아니면 null", example = "10") Integer discountRate,
        @Schema(description = "이미지 URL") String imageUrl,
        @Schema(description = "용량", example = "200g") String capacity,
        @Schema(description = "주원료 함량 %. 원재료에 적혀 있지 않으면 null", example = "91.2") Double mainIngredientRatio,
        @Schema(description = "100g(ml)당 열량 kcal. 영양성분에서 읽지 못하면 null", example = "183") Integer kcalPer100
) {
    public static IngredientCandidateResponse from(RankedCandidate candidate) {
        IngredientCandidateRow p = candidate.product();
        return new IngredientCandidateResponse(p.getId(), p.getName(), p.getPrice(), p.getSalePrice(), p.getDiscountRate(),
                p.getImageUrl(), p.getCapacity(), candidate.key().ratio(), p.getKcalPer100());
    }
}
