package com.sonchae.payment.controller.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 충전 시작 요청 — <b>금액만</b> 받는다. 사용자는 로그인 정보로 판별한다.
 *
 * <p>충전은 <b>10,000원 단위</b>다 (2026-12-22). 주문 부족분만 딱 맞춰 채우면 잔액이 늘 0원이라
 * 잔액 결제가 토스 바로 결제와 다를 게 없다 — 올려서 채우고 남은 돈을 잔액에 둔다.
 * 화면이 부족분을 만원 단위로 올려 보내고, 여기서는 단위가 어긋난 요청을 거절한다.
 * 1회·1일 한도는 사용자 등급·인증 수준과 묶이는 정책이라 아직 두지 않았다 — <b>보류</b>.
 *
 * @param amount 최소 10,000원, 10,000원 단위
 */
@Schema(description = "잔액 충전 시작 요청")
public record ChargeStartRequest(

        @Schema(description = "충전 금액 (원). 최소 10,000, 10,000 단위", example = "10000")
        @NotNull(message = "충전 금액을 입력해야 합니다.")
        @Min(value = ChargeStartRequest.UNIT, message = "충전 금액은 10,000원 이상이어야 합니다.")
        Integer amount
) {

    /** 충전 단위이자 최소 금액 (원) */
    public static final int UNIT = 10_000;

    /** 누락·최소 미달은 위 제약이 말한다 — 여기서는 단위만 본다 (오류가 두 개씩 나가지 않게) */
    @JsonIgnore
    @Schema(hidden = true)
    @AssertTrue(message = "충전 금액은 10,000원 단위여야 합니다.")
    public boolean isUnitAmount() {
        return amount == null || amount < UNIT || amount % UNIT == 0;
    }
}
