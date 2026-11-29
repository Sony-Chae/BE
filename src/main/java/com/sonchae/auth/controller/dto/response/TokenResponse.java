package com.sonchae.auth.controller.dto.response;

public record TokenResponse(String accessToken, String refreshToken) {
}
