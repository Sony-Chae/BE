package com.sonchae.auth.controller.dto.response;

/** 리프레시 토큰은 body 가 아니라 HttpOnly 쿠키로 내려간다. */
public record TokenResponse(String accessToken) {
}
