package com.sonchae.product.controller.dto.response;

import com.sonchae.product.mapper.dto.BestSellerRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;

@Schema(description = "최근 3일 많이 팔린 상품 순위")
public record BestSellersResponse(
        @Schema(description = "판매 수량이 많은 순 최대 10개. 판매 내역이 없으면 빈 배열") List<BestSellerResponse> products,
        @Schema(description = "순위를 계산한 시각 (KST, 1분마다 갱신). 아직 계산 전이면 null", example = "2026-12-15T22:50:00")
        LocalDateTime updatedAt
) {
    /** @param rows 판매 수량 내림차순 */
    public static BestSellersResponse of(List<BestSellerRow> rows, LocalDateTime updatedAt) {
        return new BestSellersResponse(IntStream.range(0, rows.size())
                .mapToObj(i -> BestSellerResponse.of(i + 1, rows.get(i)))
                .toList(), updatedAt);
    }
}
