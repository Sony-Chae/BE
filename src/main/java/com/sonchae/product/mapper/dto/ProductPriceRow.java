package com.sonchae.product.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 할인 대상 후보 (id, 원가). */
@Getter
@NoArgsConstructor
public class ProductPriceRow {
    private Long id;
    private Integer price;
}
