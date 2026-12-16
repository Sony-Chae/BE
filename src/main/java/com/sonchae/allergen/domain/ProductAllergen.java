package com.sonchae.allergen.domain;

import com.sonchae.allergen.constants.AllergenSource;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** product_allergen 1행 — 이 상품은 이 알레르기를 포함한다고 판정했고, 근거는 source 컬럼의 matchedKeyword 다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class ProductAllergen {
    private Long productId;
    private Long allergenId;
    private AllergenSource source;
    private String matchedKeyword;

    public static ProductAllergen of(Long productId, Long allergenId, AllergenSource source, String matchedKeyword) {
        return new ProductAllergen(productId, allergenId, source, matchedKeyword);
    }
}
