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

    /** 테스트·측정용. 운영 코드는 매퍼가 채운다 */
    public static IngredientCandidateRow of(Long id, String name, int price, int stockQuantity,
                                            String allergy, String rawMaterials) {
        return new IngredientCandidateRow(id, name, price, null, null, stockQuantity, null, null, allergy, rawMaterials);
    }

    /** 실제 판매가 (할인 중이면 할인가) */
    public int getSalePrice() {
        return discountedPrice != null ? discountedPrice : price;
    }

    public boolean isInStock() {
        return stockQuantity != null && stockQuantity > 0;
    }
}
