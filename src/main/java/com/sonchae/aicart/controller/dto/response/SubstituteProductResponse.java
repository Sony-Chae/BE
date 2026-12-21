package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.domain.SubstituteProduct;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;

@Schema(description = "재료를 대신할 수 있는 상품")
public record SubstituteProductResponse(
        @Schema(description = "상품 id", example = "5120") Long productId,
        @Schema(description = "상품명", example = "부대찌개용소스") String name,
        @Schema(description = "정가", example = "3980") Integer price,
        @Schema(description = "실제 판매가 (할인 중이면 할인가)", example = "3580") Integer salePrice,
        @Schema(description = "할인율. 할인 중이 아니면 null", example = "10") Integer discountRate,
        @Schema(description = "이미지 URL") String imageUrl,
        @Schema(description = "용량", example = "150g") String capacity,
        @Schema(description = "대신하는 메뉴 재료 id (재료 목록 순서). 완제품은 취향 재료·기본 조미료를 뺀 전부", example = "[17, 18, 19]")
        List<Long> coveredIngredientIds,
        @Schema(description = "대신하는 재료 이름 (coveredIngredientIds 와 같은 순서)", example = "[\"고추장\", \"고춧가루\", \"다진 마늘\"]")
        List<String> coveredIngredients,
        @Schema(description = "들어 있는 재료 id: 이 상품에 들어 있어 없어도 되지만 따로 넣으면 더 채워진다 (건더기 양·풍미). 대신하지 않으니 그 재료는 장바구니에 남는다",
                example = "[21]")
        List<Long> containedIngredientIds,
        @Schema(description = "들어 있는 재료 이름 (containedIngredientIds 와 같은 순서)", example = "[\"베이크드빈\"]")
        List<String> containedIngredients,
        @Schema(description = "메뉴와 맞는 정도. MATCH(그 메뉴) | AMBIGUOUS(포함되지만 완전히 같은 요리인지 애매, 맞음 뒤에 온다)", example = "MATCH")
        MenuFit menuFit,
        @Schema(description = "100g(ml)당 열량 kcal. 영양성분에서 읽지 못하면 null", example = "183") Integer kcalPer100
) {
    public static SubstituteProductResponse of(SubstituteProduct substitute, IngredientCandidateRow product,
                                               Map<Long, String> ingredientNames) {
        List<Long> covered = substitute.coveredIngredientIds();
        List<Long> optional = substitute.containedIngredientIds();
        return new SubstituteProductResponse(product.getId(), product.getName(), product.getPrice(), product.getSalePrice(),
                product.getDiscountRate(), product.getImageUrl(), product.getCapacity(), covered,
                covered.stream().map(ingredientNames::get).toList(), optional, optional.stream().map(ingredientNames::get).toList(),
                substitute.menuFit(), product.getKcalPer100());
    }
}
