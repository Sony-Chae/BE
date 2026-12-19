package com.sonchae.allergen.constants;

/** 상품이 어느 컬럼 때문에 알레르기로 판정됐나 (product_allergen.source). */
public enum AllergenSource {
    /** product.allergy 표시에 적혀 있다 */
    LABEL,
    /** 표시에는 없어도 product.raw_materials 원재료에 들어 있다 */
    RAW
}
