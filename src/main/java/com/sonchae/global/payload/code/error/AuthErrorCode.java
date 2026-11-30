package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum AuthErrorCode implements BaseCode {

    // 액세스 토큰 (JwtAuthenticationFilter → JwtAuthenticationEntryPoint)
    _EMPTY_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-EMPTY_TOKEN", "인증 토큰이 없습니다."),
    _EXPIRED_ACCESS_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-EXPIRED_ACCESS_TOKEN", "만료된 액세스 토큰입니다."),
    _INVALID_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-INVALID_TOKEN", "유효하지 않은 토큰입니다."),

    // 리프레시 토큰 (HttpOnly 쿠키)
    _EMPTY_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-EMPTY_REFRESH_TOKEN", "리프레시 토큰 쿠키가 없습니다. 다시 로그인해 주세요."),
    _EXPIRED_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-EXPIRED_REFRESH_TOKEN", "만료된 리프레시 토큰입니다. 다시 로그인해 주세요."),
    _INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401-INVALID_REFRESH_TOKEN", "유효하지 않거나 이미 사용된 리프레시 토큰입니다."),

    // 인가
    _FORBIDDEN(HttpStatus.FORBIDDEN, "AUTH403-FORBIDDEN", "접근 권한이 없습니다."),

    // 카카오
    _KAKAO_LOGIN_FAILED(HttpStatus.UNAUTHORIZED, "AUTH401-KAKAO_LOGIN_FAILED", "카카오 인가 코드가 유효하지 않습니다."),
    _KAKAO_UNAVAILABLE(HttpStatus.BAD_GATEWAY, "AUTH502-KAKAO_UNAVAILABLE", "카카오 서버와 통신하지 못했습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
