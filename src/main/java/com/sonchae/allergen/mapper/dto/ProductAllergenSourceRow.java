package com.sonchae.allergen.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 판정에 필요한 상품 컬럼만 (id, 표시, 원재료). */
@Getter
@NoArgsConstructor
public class ProductAllergenSourceRow {
    private Long id;
    private String allergy;
    private String rawMaterials;
}
