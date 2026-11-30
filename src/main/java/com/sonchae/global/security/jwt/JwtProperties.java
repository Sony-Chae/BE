package com.sonchae.global.security.jwt;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param secret                 Base64 인코딩된 HMAC 키 (디코딩 후 32바이트 이상)
 * @param accessTokenExpiration  loadtest 프로필에서는 부하 테스트 도중 만료되지 않게 길게 잡는다
 * @param refreshCookie          리프레시 토큰을 담는 HttpOnly 쿠키 옵션
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        String issuer,
        Duration accessTokenExpiration,
        Duration refreshTokenExpiration,
        RefreshCookie refreshCookie
) {

    /** @param sameSite Lax | Strict | None */
    public record RefreshCookie(boolean secure, String sameSite) {
    }
}
