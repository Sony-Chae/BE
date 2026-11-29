package com.sonchae.global.security.jwt;

/** @param refreshTokenId 리프레시 토큰의 jti. Redis 저장 키로 쓴다 */
public record JwtToken(String accessToken, String refreshToken, String refreshTokenId) {
}
