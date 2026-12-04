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
    private Integer discountRate;     // 할인 중이 아니면 null
    private Integer discountedPrice;  // 할인 중이 아니면 null

    /** 실제 판매가. 가격 정렬·커서 기준 */
    public int getSalePrice() {
        return discountedPrice != null ? discountedPrice : price;
    }
}
