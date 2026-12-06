package com.sonchae.dev.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

@Schema(description = "실험용 잔액 세팅 요청")
public record DevWalletRequest(

        @Schema(description = "잔액을 넣을 더미 회원 수 (id 오름차순). 생략하면 전체", example = "1000")
        @Min(value = 1, message = "userCount 는 1 이상이어야 합니다.")
        @Max(value = 50_000, message = "userCount 는 50000 이하여야 합니다.")
        Integer userCount,

        @Schema(description = "회원당 넣을 잔액 (원)", example = "100000")
        @NotNull(message = "balance 는 필수입니다.")
        @Min(value = 0, message = "balance 는 0 이상이어야 합니다.")
        Integer balance
) {
}
