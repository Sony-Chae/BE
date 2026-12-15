package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.BestSellerRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "판매 순위 1건")
public record BestSellerResponse(
        @Schema(description = "순위 (1부터)", example = "1") int rank,
        @Schema(description = "상품 (목록 조회와 같은 형태)") ProductSummaryResponse product,
        @Schema(description = "최근 3일 판매 수량", example = "128") long soldCount
) {
    public static BestSellerResponse of(int rank, BestSellerRow row) {
        return new BestSellerResponse(rank, ProductSummaryResponse.from(row), row.getSoldCount());
    }
}
