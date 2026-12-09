package com.sonchae.dev.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "실험 데이터 세팅 결과")
public record DevSetupResponse(

        @Schema(description = "영향받은 행 수", example = "1000") int affected,

        @Schema(description = "무엇을 했는지", example = "회원 1000명의 잔액을 100000원으로 설정 (CHARGE 원장 포함)")
        String detail
) {
    public static DevSetupResponse of(int affected, String detail) {
        return new DevSetupResponse(affected, detail);
    }
}
