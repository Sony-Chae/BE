package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.ProductSummaryRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "상품 목록 아이템")
public record ProductSummaryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "깐쇼새우") String name,
        @Schema(example = "9800") int price,
        @Schema(example = "120") int stockQuantity,
        @Schema(description = "재고 0 여부") boolean soldOut,
        String imageUrl,
        @Schema(example = "축산물") String productGb,
        @Schema(example = "405") Long categoryId,
        @Schema(example = "즉석·냉동 간편식") String categoryName
) {
    public static ProductSummaryResponse from(ProductSummaryRow row) {
        return new ProductSummaryResponse(row.getId(), row.getName(), row.getPrice(), row.getStockQuantity(),
                row.getStockQuantity() <= 0, row.getImageUrl(), row.getProductGb(),
                row.getCategoryId(), row.getCategoryName());
    }
}
