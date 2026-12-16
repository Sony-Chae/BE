package com.sonchae.order.controller.dto.response;

import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.payment.constants.PaymentMethod;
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
 * discountAmount        쿠폰 할인          Σ 상품별 쿠폰 할인액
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

        @Schema(description = "주문서 유효시각 (KST). 표시·기록용이다", example = "2026-12-17T19:07:55")
        LocalDateTime expiresAt,

        @Schema(description = "만료까지 남은 초. <b>카운트다운은 기기 시계 대신 이 값으로 계산한다</b> "
                + "(기기 시계가 틀려도 맞다). 이미 만료됐거나 PENDING 이 아니면 0", example = "587")
        long secondsUntilExpire,

        @Schema(description = "주문 상품 목록") List<OrderItemResponse> items,

        @Schema(description = "정가 합계", example = "6400") int listAmount,
        @Schema(description = "상품 할인 합계", example = "640") int productDiscountAmount,
        @Schema(description = "상품 금액 합계 (상품 할인 반영)", example = "5760") int itemsAmount,
        @Schema(description = "쿠폰 할인 합계", example = "0") int discountAmount,
        @Schema(description = "배송비", example = "3000") int shippingAmount,
        @Schema(description = "결제 금액", example = "8760") int totalAmount,

        @Schema(description = "결제 완료 시각") LocalDateTime paidAt,
        @Schema(description = "취소 시각") LocalDateTime canceledAt,
        @Schema(description = "주문서 생성 시각") LocalDateTime createdAt,

        @Schema(description = "돈이 오간 결제 수단. 결제 전이거나 실패만 있으면 null. "
                + "취소된 주문도 무엇으로 결제했었는지 남는다", example = "WALLET")
        PaymentMethod paidMethod
) {
    public static OrderResponse of(OrderRow order, List<OrderItemRow> itemRows) {
        List<OrderItemResponse> items = itemRows.stream().map(OrderItemResponse::from).toList();
        int listAmount = items.stream().mapToInt(OrderItemResponse::lineListAmount).sum();
        return new OrderResponse(
                order.orderId(),
                order.status(),
                order.payable(),
                order.expiresAt(),
                order.secondsUntilExpire(),
                items,
                listAmount,
                listAmount - order.itemsAmount(),
                order.itemsAmount(),
                order.discountAmount(),
                order.shippingAmount(),
                order.totalAmount(),
                order.paidAt(),
                order.canceledAt(),
                order.createdAt(),
                order.paidMethod());
    }
}
