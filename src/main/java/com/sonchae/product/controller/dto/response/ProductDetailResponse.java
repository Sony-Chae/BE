package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.ProductDetailRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "상품 상세")
public record ProductDetailResponse(
        Long id,
        @Schema(description = "품목보고번호") String reportNo,
        String name,
        @Schema(description = "정가", example = "9800") int price,
        @Schema(description = "할인율(%). 할인 중이 아니면 null", example = "13") Integer discountRate,
        @Schema(description = "할인가 (10원 단위 반올림). 할인 중이 아니면 null", example = "8530") Integer discountedPrice,
        int stockQuantity,
        boolean soldOut,
        @Schema(example = "식품") String productGb,
        CategoryInfo category,
        String manufacturer,
        String seller,
        String capacity,
        String allergy,
        String rawMaterials,
        String nutrient,
        String imageUrl,
        String metaImageUrl,
        LocalDateTime createdAt
) {
    @Schema(description = "카테고리 (소분류 + 대분류)")
    public record CategoryInfo(Long id, String name, Long parentId, String parentName) {
    }

    public static ProductDetailResponse from(ProductDetailRow r) {
        return new ProductDetailResponse(r.getId(), r.getReportNo(), r.getName(), r.getPrice(), r.getDiscountRate(),
                r.getDiscountedPrice(), r.getStockQuantity(),
                r.getStockQuantity() <= 0, r.getProductGb(),
                new CategoryInfo(r.getCategoryId(), r.getCategoryName(), r.getParentCategoryId(), r.getParentCategoryName()),
                r.getManufacturer(), r.getSeller(), r.getCapacity(), r.getAllergy(), r.getRawMaterials(),
                r.getNutrient(), r.getImageUrl(), r.getMetaImageUrl(), r.getCreatedAt());
    }
}
