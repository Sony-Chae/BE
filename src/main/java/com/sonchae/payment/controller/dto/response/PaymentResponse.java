package com.sonchae.payment.controller.dto.response;

import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "결제 결과")
public record PaymentResponse(

        @Schema(description = "결제 시도 id", example = "1") Long paymentId,
        @Schema(example = "1") Long orderId,
        @Schema(example = "WALLET") PaymentMethod method,
        @Schema(example = "PAID") PaymentStatus status,

        @Schema(description = "결제 금액. 주문서가 확정한 금액이다", example = "13240") int amount,
        @Schema(description = "결제 후 잔액", example = "6760") int balanceAfter
) {
    public static PaymentResponse paid(Long paymentId, Long orderId, PaymentMethod method,
                                       int amount, int balanceAfter) {
        return new PaymentResponse(paymentId, orderId, method, PaymentStatus.PAID, amount, balanceAfter);
    }
}
