package com.sonchae.global.security.handler;

import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.security.jwt.JwtAuthenticationException;
import com.sonchae.global.security.jwt.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** 인증이 필요한 경로에 인증 없이 들어온 경우 401. 필터가 남긴 토큰 오류가 있으면 그 코드로 응답한다. */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        AuthErrorCode errorCode = request.getAttribute(JwtAuthenticationFilter.EXCEPTION_ATTRIBUTE)
                instanceof JwtAuthenticationException e
                ? e.getErrorCode()
                : AuthErrorCode._EMPTY_TOKEN;

        response.setStatus(errorCode.getHttpStatus().value());
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(errorCode.getReasonHttpStatus()));
    }
}
