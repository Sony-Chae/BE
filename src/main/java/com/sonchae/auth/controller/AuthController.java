package com.sonchae.auth.controller;

import com.sonchae.auth.controller.dto.request.KakaoLoginRequest;
import com.sonchae.auth.controller.dto.response.TokenResponse;
import com.sonchae.auth.controller.specification.AuthSpecification;
import com.sonchae.auth.controller.support.RefreshTokenCookie;
import com.sonchae.auth.service.AuthService;
import com.sonchae.global.security.jwt.JwtToken;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 액세스 토큰은 응답 body, 리프레시 토큰은 HttpOnly 쿠키(Set-Cookie)로 내려준다. */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController implements AuthSpecification {

    private final AuthService authService;
    private final RefreshTokenCookie refreshTokenCookie;

    @PostMapping("/kakao")
    public ResponseEntity<TokenResponse> kakaoLogin(@Valid @RequestBody KakaoLoginRequest request) {
        return withRefreshCookie(authService.loginWithKakao(request.authorizationCode()));
    }

    @PostMapping("/reissue")
    public ResponseEntity<TokenResponse> reissue(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        return withRefreshCookie(authService.reissue(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = RefreshTokenCookie.NAME, required = false) String refreshToken) {
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.delete())
                .build();
    }

    private ResponseEntity<TokenResponse> withRefreshCookie(JwtToken token) {

        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, refreshTokenCookie.create(token.refreshToken()))
                .body(new TokenResponse(token.accessToken()));
    }
}
