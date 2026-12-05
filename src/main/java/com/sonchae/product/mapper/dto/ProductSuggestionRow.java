package com.sonchae.product.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 자동완성 1건 (상품명 + 소분류). 같은 소분류의 같은 이름은 한 건으로 묶는다. */
@Getter
@NoArgsConstructor
public class ProductSuggestionRow {
    private String name;
    private Long categoryId;
    private String categoryName;
}
