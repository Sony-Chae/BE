package com.sonchae.payment.controller.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sonchae.order.constants.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 주문 취소 결과. 결제 전 취소는 환불 정보가 없어 해당 필드가 JSON 에서 빠진다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "주문 취소 결과")
public record OrderCancelResponse(

        @Schema(example = "19") Long orderId,
        @Schema(description = "취소 후 주문 상태", example = "CANCELED") OrderStatus orderStatus,

        @Schema(description = "환불이 일어났는가. 결제 전 취소면 false", example = "true") boolean refunded,

        @Schema(description = "환불된 결제 시도 id. 환불이 없으면 생략", example = "1") Long paymentId,
        @Schema(description = "환불 금액. 결제할 때 실제로 받은 금액. 환불이 없으면 생략", example = "14100")
        Integer refundedAmount,
        @Schema(description = "환불 후 잔액. 환불이 없으면 생략", example = "50000") Integer balanceAfter
) {
    /** 결제 전 취소 — 되돌릴 자원이 없다 */
    public static OrderCancelResponse withoutRefund(Long orderId) {
        return new OrderCancelResponse(orderId, OrderStatus.CANCELED, false, null, null, null);
    }

    /**
     * 토스 결제의 취소 — 돈은 카드사·토스 쪽으로 돌아가므로 우리 잔액은 변하지 않는다.
     * 그래서 {@code balanceAfter} 가 없다. 실제 환급 시점은 결제 수단이 정한다
     */
    public static OrderCancelResponse withPgRefund(Long orderId, Long paymentId, int amount) {
        return new OrderCancelResponse(orderId, OrderStatus.CANCELED, true, paymentId, amount, null);
    }

    /** 결제 후 취소 — 잔액·재고를 복구했다 */
    public static OrderCancelResponse withRefund(Long orderId, Long paymentId, int amount, int balanceAfter) {
        return new OrderCancelResponse(orderId, OrderStatus.CANCELED, true, paymentId, amount, balanceAfter);
    }
}
