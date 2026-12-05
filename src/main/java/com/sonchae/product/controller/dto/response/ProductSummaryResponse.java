package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.ProductSummaryRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "상품 목록 아이템")
public record ProductSummaryResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "깐쇼새우") String name,
        @Schema(description = "정가", example = "9800") int price,
        @Schema(description = "할인율(%). 할인 중이 아니면 null", example = "13") Integer discountRate,
        @Schema(description = "할인가 (10원 단위 반올림). 할인 중이 아니면 null", example = "8530") Integer discountedPrice,
        @Schema(example = "120") int stockQuantity,
        @Schema(description = "재고 0 여부") boolean soldOut,
        String imageUrl,
        @Schema(example = "축산물") String productGb,
        @Schema(example = "405") Long categoryId,
        @Schema(example = "즉석·냉동 간편식") String categoryName
) {
    public static ProductSummaryResponse from(ProductSummaryRow row) {
        return new ProductSummaryResponse(row.getId(), row.getName(), row.getPrice(), row.getDiscountRate(), row.getDiscountedPrice(),
                row.getStockQuantity(),
                row.getStockQuantity() <= 0, row.getImageUrl(), row.getProductGb(),
                row.getCategoryId(), row.getCategoryName());
    }
}
