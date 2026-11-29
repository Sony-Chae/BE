package com.sonchae.global.security.jwt;

import com.sonchae.global.payload.code.error.AuthErrorCode;
import lombok.Getter;
import org.springframework.security.core.AuthenticationException;

/** 필터에서 발생한 액세스 토큰 오류. EntryPoint 가 errorCode 로 401 응답을 만든다. */
@Getter
public class JwtAuthenticationException extends AuthenticationException {

    private final AuthErrorCode errorCode;

    public JwtAuthenticationException(AuthErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
    }

    public JwtAuthenticationException(AuthErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
    }
}
