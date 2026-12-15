package com.sonchae.order.controller.dto.response;

import com.sonchae.order.mapper.dto.OrderItemRow;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "주문 상품")
public record OrderItemResponse(

        @Schema(example = "1") Long productId,
        @Schema(example = "서울우유 1L") String productName,
        @Schema(description = "현재 상품 이미지 (스냅샷이 아니다)") String imageUrl,

        @Schema(description = "주문 시점 정가", example = "3200") int originalPrice,
        @Schema(description = "주문 시점 적용 단가 (상품 할인 반영)", example = "2880") int unitPrice,
        @Schema(example = "2") int quantity,

        @Schema(description = "줄 정가 합계 = 정가 × 수량", example = "6400") int lineListAmount,
        @Schema(description = "줄 합계 = 적용 단가 × 수량", example = "5760") int lineAmount,

        @Schema(description = "이 상품에 나눠진 쿠폰 할인액", example = "3000") int discountAmount,
        @Schema(description = "이 상품에 적용한 쿠폰 발급 id. 없으면 null", example = "15") Long couponHistoryId
) {
    public static OrderItemResponse from(OrderItemRow row) {
        return new OrderItemResponse(
                row.productId(),
                row.productName(),
                row.imageUrl(),
                row.originalPrice(),
                row.unitPrice(),
                row.quantity(),
                row.originalPrice() * row.quantity(),
                row.unitPrice() * row.quantity(),
                row.discountAmount(),
                row.couponHistoryId());
    }
}
