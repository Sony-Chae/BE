package com.sonchae.payment.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/**
 * 충전 시작 요청 — <b>금액만</b> 받는다. 사용자는 로그인 정보로 판별한다.
 *
 * <p>단위를 강제하지 않는다 (10,000원 단위 같은 제약 없음). 1회·1일 한도는 사용자 등급·인증
 * 수준과 묶이는 정책이라 아직 두지 않았다 — <b>보류</b>.
 *
 * @param amount 최소 1,000원. 카드 결제라 더 작으면 수수료가 금액에 가까워진다
 */
@Schema(description = "잔액 충전 시작 요청")
public record ChargeStartRequest(

        @Schema(description = "충전 금액 (원). 최소 1,000", example = "10000")
        @NotNull(message = "충전 금액을 입력해야 합니다.")
        @Min(value = 1_000, message = "충전 금액은 1,000원 이상이어야 합니다.")
        Integer amount
) {
}
