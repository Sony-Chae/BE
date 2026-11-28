package com.sonchae.product.domain;

import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Product {
    private Long id;
    private String reportNo;
    private String name;
    private Long categoryId;
    private String rawCategory;
    private String productGb;
    private String manufacturer;
    private String seller;
    private String capacity;
    private String allergy;
    private String rawMaterials;
    private String nutrient;
    private String imageUrl;
    private String metaImageUrl;
    private Integer price;
    private Integer stockQuantity;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
