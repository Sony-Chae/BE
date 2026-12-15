package com.sonchae.payment.controller.dto.response;

import com.sonchae.payment.domain.PgTransaction;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 충전 시작 응답. <b>프론트가 이 값으로 토스 결제창을 띄운다.</b>
 *
 * <p>내부 id({@code wallet_charge.id} · {@code pg_transaction.id})는 내보내지 않는다 —
 * 이후 확정·조회는 {@code orderId} 로 찾는다.
 *
 * @param orderId   우리가 만든 주문번호(UUID v4). 결제창의 orderId 로 그대로 넘긴다
 * @param amount    결제창에 설정할 금액. V2 SDK 는 객체로 받는다 — {@code { value, currency: "KRW" }}
 * @param orderName 토스 대시보드·영수증에 남는 문구
 */
@Schema(description = "잔액 충전 시작 응답")
public record ChargeStartResponse(

        @Schema(description = "주문번호 (UUID v4)", example = "a3f1c8e2-1b4d-4c7a-9f10-2e5b8c7d0a31")
        String orderId,

        @Schema(description = "충전 금액 (원)", example = "10000")
        int amount,

        @Schema(description = "결제창에 표시할 주문명", example = "잔액 충전")
        String orderName
) {

    /** 토스 대시보드에 일관된 문구가 남도록 서버가 정한다 (최대 100자). */
    private static final String ORDER_NAME = "잔액 충전";

    public static ChargeStartResponse from(PgTransaction transaction) {
        return new ChargeStartResponse(transaction.getPgOrderId(), transaction.getAmount(), ORDER_NAME);
    }
}
