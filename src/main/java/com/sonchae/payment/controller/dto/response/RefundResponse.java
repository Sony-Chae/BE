package com.sonchae.payment.controller.dto.response;

import com.sonchae.order.constants.OrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "환불 결과")
public record RefundResponse(

        @Schema(description = "환불된 결제 시도 id", example = "1") Long paymentId,
        @Schema(example = "19") Long orderId,

        @Schema(description = "주문 상태. 환불되면 CANCELED", example = "CANCELED") OrderStatus orderStatus,

        @Schema(description = "환불 금액. 결제할 때 실제로 받은 금액이다", example = "14100") int amount,
        @Schema(description = "환불 후 잔액", example = "50000") int balanceAfter
) {
    public static RefundResponse of(Long paymentId, Long orderId, int amount, int balanceAfter) {
        return new RefundResponse(paymentId, orderId, OrderStatus.CANCELED, amount, balanceAfter);
    }
}
