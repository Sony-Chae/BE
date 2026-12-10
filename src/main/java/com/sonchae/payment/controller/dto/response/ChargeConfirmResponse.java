package com.sonchae.payment.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 충전 확정 응답.
 *
 * <p>이미 반영된 충전을 다시 확정해도 <b>같은 모양으로 200</b> 을 돌려준다 —
 * 사용자가 successUrl 에서 새로고침하면 확정 요청이 또 오는데, 그때 409 를 주면
 * 실제로는 성공한 충전이 "실패" 로 보인다.
 *
 * @param balance 충전 후 잔액. 프론트가 별도 조회 없이 화면을 갱신한다
 */
@Schema(description = "잔액 충전 확정 응답")
public record ChargeConfirmResponse(

        @Schema(description = "주문번호", example = "a3f1c8e2-1b4d-4c7a-9f10-2e5b8c7d0a31")
        String orderId,

        @Schema(description = "충전 금액 (원)", example = "10000")
        int amount,

        @Schema(description = "충전 후 잔액 (원)", example = "60000")
        int balance
) {

    public static ChargeConfirmResponse of(String orderId, int amount, int balance) {
        return new ChargeConfirmResponse(orderId, amount, balance);
    }
}
