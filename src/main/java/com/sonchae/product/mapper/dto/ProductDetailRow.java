package com.sonchae.product.mapper.dto;

import java.time.LocalDateTime;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class ProductDetailRow {
    private Long id;
    private String reportNo;
    private String name;
    private Integer price;
    private Integer stockQuantity;
    private String productGb;
    private Long categoryId;
    private String categoryName;
    private Long parentCategoryId;
    private String parentCategoryName;
    private String manufacturer;
    private String seller;
    private String capacity;
    private String allergy;
    private String rawMaterials;
    private String nutrient;
    private String imageUrl;
    private String metaImageUrl;
    private LocalDateTime createdAt;
    private Integer discountRate;     // 할인 중이 아니면 null
    private Integer discountedPrice;  // 할인 중이 아니면 null
}
