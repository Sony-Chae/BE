package com.sonchae.payment.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 충전 확정 요청. 프론트가 결제창의 successUrl 에서 받은 값을 그대로 넘긴다.
 *
 * <p><b>amount 는 검증용이고 승인에 쓰지 않는다.</b> 승인 요청에는 서버가 저장한 금액을 보낸다 —
 * 클라이언트가 보낸 숫자를 그대로 외부에 넘기면 위조를 그대로 승인한다.
 *
 * @param paymentKey 토스가 발급해 successUrl 로 전달한 값. 불투명하므로 형식을 검증하지 않는다
 * @param amount     successUrl 로 받은 금액. 우리가 저장한 값과 다르면 거절한다
 */
@Schema(description = "잔액 충전 확정 요청")
public record ChargeConfirmRequest(

        @Schema(description = "토스 결제 키", example = "5EnNZRJGvaBX7zk2yd8ydw26XvwXkLrx9POLqKQjmAw4b0e1")
        @NotBlank(message = "결제 키가 필요합니다.")
        String paymentKey,

        @Schema(description = "결제창에서 확인된 금액 (원)", example = "10000")
        @NotNull(message = "결제 금액이 필요합니다.")
        Integer amount
) {
}
