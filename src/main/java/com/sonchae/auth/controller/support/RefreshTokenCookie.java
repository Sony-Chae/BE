package com.sonchae.auth.controller.support;

import com.sonchae.global.security.jwt.JwtProperties;
import com.sonchae.global.security.jwt.JwtProperties.RefreshCookie;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰을 담는 쿠키.
 * <ul>
 *   <li>HttpOnly: JS 에서 읽을 수 없어 XSS 로 탈취되지 않는다</li>
 *   <li>Path=/api/auth: 재발급·로그아웃 요청에만 실리고 일반 API 요청에는 붙지 않는다</li>
 *   <li>SameSite=Lax: 다른 사이트에서 보낸 POST 에는 쿠키가 붙지 않아 CSRF 로 재발급·로그아웃을 일으킬 수 없다</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenCookie {

    public static final String NAME = "refreshToken";
    private static final String PATH = "/api/auth";

    private final JwtProperties properties;

    public String create(String refreshToken) {
        return base(refreshToken)
                .maxAge(properties.refreshTokenExpiration())
                .build()
                .toString();
    }

    /** 같은 이름·Path 로 Max-Age=0 을 내려 브라우저에서 지운다. */
    public String delete() {
        return base("")
                .maxAge(0)
                .build()
                .toString();
    }

    private ResponseCookie.ResponseCookieBuilder base(String value) {
        RefreshCookie cookie = properties.refreshCookie();
        return ResponseCookie.from(NAME, value)
                .httpOnly(true)
                .secure(cookie.secure())
                .sameSite(cookie.sameSite())
                .path(PATH);
    }
}
