package com.sonchae.product.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** AI 장바구니 재료 후보 1건. 알레르기 판정과 함량 정렬에 쓰는 표시·원재료까지 읽는다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class IngredientCandidateRow {
    private Long id;
    private String name;
    private Integer price;
    private Integer discountRate;     // 할인 중이 아니면 null
    private Integer discountedPrice;  // 할인 중이 아니면 null
    private Integer stockQuantity;
    private String imageUrl;
    private String capacity;
    private String allergy;
    private String rawMaterials;
    private String nutrient;

    /** 테스트·측정용. 운영 코드는 매퍼가 채운다 */
    public static IngredientCandidateRow of(Long id, String name, int price, int stockQuantity,
                                            String allergy, String rawMaterials) {
        return new IngredientCandidateRow(id, name, price, null, null, stockQuantity, null, null, allergy, rawMaterials, null);
    }

    /** 테스트용: 영양성분 글까지 */
    public static IngredientCandidateRow of(Long id, String name, int price, int stockQuantity,
                                            String allergy, String rawMaterials, String nutrient) {
        return new IngredientCandidateRow(id, name, price, null, null, stockQuantity, null, null, allergy, rawMaterials, nutrient);
    }

    /** 100g(ml)당 열량 (kcal). 영양성분 글에서 못 읽으면 null ({@link com.sonchae.aicart.domain.Calories}) */
    public Integer getKcalPer100() {
        return com.sonchae.aicart.domain.Calories.per100(nutrient);
    }

    /** 실제 판매가 (할인 중이면 할인가) */
    public int getSalePrice() {
        return discountedPrice != null ? discountedPrice : price;
    }

    public boolean isInStock() {
        return stockQuantity != null && stockQuantity > 0;
    }
}
