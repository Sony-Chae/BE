package com.sonchae.auth.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record KakaoLoginRequest(
        @Schema(description = "카카오가 redirect_uri 로 넘겨준 인가 코드 (1회용)")
        @NotBlank(message = "authorizationCode 는 필수입니다.")
        String authorizationCode
) {
}
