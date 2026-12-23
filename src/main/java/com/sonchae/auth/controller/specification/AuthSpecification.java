package com.sonchae.auth.controller.specification;

import com.sonchae.auth.controller.dto.request.KakaoLoginRequest;
import com.sonchae.auth.controller.dto.response.TokenResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "인증", description = "카카오 로그인, 토큰 재발급, 로그아웃")
public interface AuthSpecification {

    @Operation(summary = "카카오 로그인",
            description = "프론트가 카카오 인가 페이지(https://kauth.kakao.com/oauth/authorize)에서 받은 인가 코드를 보내면 "
                    + "서버가 카카오와 토큰을 교환하고 회원 정보를 조회해 JWT 를 발급합니다. 처음 로그인하면 자동 가입됩니다.\n\n"
                    + "- 액세스 토큰은 body, 리프레시 토큰은 `Set-Cookie: refreshToken` (HttpOnly, Path=/api/auth) 으로 내려갑니다.\n"
                    + "- 프론트는 fetch 에 `credentials: 'include'` 를 줘야 쿠키가 저장·전송됩니다.\n"
                    + "- 인가 요청의 redirect_uri 는 서버 설정(KAKAO_REDIRECT_URI)과 같아야 합니다.\n"
                    + "- 인가 코드는 1회용입니다. 같은 코드로 다시 요청하면 401 (AUTH401-KAKAO_LOGIN_FAILED).")
    @ApiResponse(responseCode = "200", description = "로그인 성공")
    @ApiResponse(responseCode = "401", description = "유효하지 않거나 이미 사용한 인가 코드 (AUTH401-KAKAO_LOGIN_FAILED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "502", description = "카카오 서버 통신 실패 (AUTH502-KAKAO_UNAVAILABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<TokenResponse> kakaoLogin(KakaoLoginRequest request);

    @Operation(summary = "토큰 재발급",
            description = "refreshToken 쿠키로 액세스 토큰을 새로 발급합니다. 요청 body 는 없습니다.\n\n"
                    + "- 리프레시 토큰도 매번 새로 발급해 쿠키를 교체합니다(rotation). 사용한 토큰은 즉시 폐기됩니다.\n"
                    + "- 페이지 새로고침으로 메모리의 액세스 토큰이 사라졌을 때도 이 API 로 다시 받습니다.")
    @ApiResponse(responseCode = "200", description = "재발급 성공")
    @ApiResponse(responseCode = "401",
            description = "쿠키 없음(AUTH401-EMPTY_REFRESH_TOKEN), 만료(AUTH401-EXPIRED_REFRESH_TOKEN), "
                    + "이미 사용·로그아웃된 토큰이거나 탈퇴한 회원(AUTH401-INVALID_REFRESH_TOKEN)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<TokenResponse> reissue(@Parameter(hidden = true) String refreshToken);

    @Operation(summary = "로그아웃",
            description = "Redis 의 리프레시 토큰을 지우고 refreshToken 쿠키를 삭제(Max-Age=0)합니다.\n\n"
                    + "- 액세스 토큰은 블랙리스트를 두지 않으므로 만료(기본 15분)까지 유효합니다. 프론트는 메모리에서 버리면 됩니다.\n"
                    + "- 쿠키가 없거나 이미 만료된 토큰이어도 항상 204 입니다.")
    @ApiResponse(responseCode = "204", description = "로그아웃 성공")
    ResponseEntity<Void> logout(@Parameter(hidden = true) String refreshToken);
}
