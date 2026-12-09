package com.sonchae.order.controller.dto.response;

import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderItemSummaryRow;
import com.sonchae.order.mapper.dto.OrderSummaryRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문 목록 한 줄. 상품 전체를 내리지 않고 대표 상품 하나와 항목 수만 준다
 * ("서울우유 1L 외 2건"). 전체 상품은 상세 조회에서 본다.
 */
@Schema(description = "주문 목록 항목")
public record OrderSummaryResponse(

        @Schema(example = "1") Long orderId,
        @Schema(example = "PENDING") OrderStatus status,

        @Schema(description = "지금 결제할 수 있는가. PENDING 인데 false 면 만료된 주문서다", example = "true")
        boolean payable,

        @Schema(description = "결제 금액", example = "13240") int totalAmount,

        @Schema(description = "대표 상품명 (첫 번째 주문 상품)", example = "서울우유 1L")
        String representativeProductName,

        @Schema(description = "대표 상품 이미지") String representativeImageUrl,

        @Schema(description = "주문 상품 종류 수. 2 이상이면 '외 N건' 으로 표시한다", example = "3")
        int itemCount,

        @Schema(description = "주문서 유효시각 (KST)") LocalDateTime expiresAt,
        @Schema(description = "주문 시각") LocalDateTime createdAt
) {
    /** items 는 이 주문의 상품들 (주문 상품 id 순). 비어 있을 수 없지만 방어적으로 처리한다. */
    public static OrderSummaryResponse of(OrderSummaryRow order, List<OrderItemSummaryRow> items) {
        OrderItemSummaryRow representative = items.isEmpty() ? null : items.getFirst();
        return new OrderSummaryResponse(
                order.orderId(),
                order.status(),
                order.payable(),
                order.totalAmount(),
                representative == null ? null : representative.productName(),
                representative == null ? null : representative.imageUrl(),
                items.size(),
                order.expiresAt(),
                order.createdAt());
    }
}
