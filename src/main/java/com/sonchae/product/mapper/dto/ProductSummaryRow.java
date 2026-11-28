package com.sonchae.product.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class ProductSummaryRow {
    private Long id;
    private String name;
    private Integer price;
    private Integer stockQuantity;
    private String imageUrl;
    private String productGb;
    private Long categoryId;
    private String categoryName;
}
