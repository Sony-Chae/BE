package com.sonchae.order.controller.dto.response;

import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 주문서. 금액 구성은 장바구니 응답과 같은 이름을 쓴다 (listAmount · productDiscountAmount · itemsAmount).
 *
 * <pre>
 * listAmount            정가 합계          Σ originalPrice × quantity
 * productDiscountAmount 상품 할인          listAmount - itemsAmount
 * itemsAmount           상품 금액 합계      Σ unitPrice × quantity
 * discountAmount        쿠폰 할인          현재 구현은 항상 0
 * shippingAmount        배송비
 * totalAmount           결제 금액          itemsAmount - discountAmount + shippingAmount
 * </pre>
 */
@Schema(description = "주문서")
public record OrderResponse(

        @Schema(example = "1") Long orderId,

        @Schema(description = "저장된 주문 상태", example = "PENDING") OrderStatus status,

        @Schema(description = "지금 결제할 수 있는가. status 가 PENDING 이고 아직 만료되지 않았을 때만 true. "
                + "status=PENDING 인데 payable=false 면 만료된 주문서다", example = "true")
        boolean payable,

        @Schema(description = "주문서 유효시각 (KST)") LocalDateTime expiresAt,

        @Schema(description = "주문 상품 목록") List<OrderItemResponse> items,

        @Schema(description = "정가 합계", example = "6400") int listAmount,
        @Schema(description = "상품 할인 합계", example = "640") int productDiscountAmount,
        @Schema(description = "상품 금액 합계 (상품 할인 반영)", example = "5760") int itemsAmount,
        @Schema(description = "쿠폰 할인 (현재 구현은 항상 0)", example = "0") int discountAmount,
        @Schema(description = "배송비", example = "3000") int shippingAmount,
        @Schema(description = "결제 금액", example = "8760") int totalAmount,

        @Schema(description = "결제 완료 시각") LocalDateTime paidAt,
        @Schema(description = "취소 시각") LocalDateTime canceledAt,
        @Schema(description = "주문서 생성 시각") LocalDateTime createdAt
) {
    public static OrderResponse of(OrderRow order, List<OrderItemRow> itemRows) {
        List<OrderItemResponse> items = itemRows.stream().map(OrderItemResponse::from).toList();
        int listAmount = items.stream().mapToInt(OrderItemResponse::lineListAmount).sum();
        return new OrderResponse(
                order.orderId(),
                order.status(),
                order.payable(),
                order.expiresAt(),
                items,
                listAmount,
                listAmount - order.itemsAmount(),
                order.itemsAmount(),
                order.discountAmount(),
                order.shippingAmount(),
                order.totalAmount(),
                order.paidAt(),
                order.canceledAt(),
                order.createdAt());
    }
}
