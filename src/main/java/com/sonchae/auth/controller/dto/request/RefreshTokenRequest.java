package com.sonchae.auth.controller.dto.request;

import jakarta.validation.constraints.NotBlank;

/** 재발급·로그아웃 공용 */
public record RefreshTokenRequest(
        @NotBlank(message = "refreshToken 은 필수입니다.")
        String refreshToken
) {
}
