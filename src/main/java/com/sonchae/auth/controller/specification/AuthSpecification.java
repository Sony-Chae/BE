package com.sonchae.auth.controller.specification;

import com.sonchae.auth.controller.dto.request.KakaoLoginRequest;
import com.sonchae.auth.controller.dto.request.RefreshTokenRequest;
import com.sonchae.auth.controller.dto.response.TokenResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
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
                    + "- 인가 요청의 redirect_uri 는 서버 설정(KAKAO_REDIRECT_URI)과 같아야 합니다.\n"
                    + "- 인가 코드는 1회용입니다. 같은 코드로 다시 요청하면 401 (AUTH401-KAKAO_LOGIN_FAILED).")
    @ApiResponse(responseCode = "200", description = "로그인 성공")
    @ApiResponse(responseCode = "401", description = "유효하지 않거나 이미 사용한 인가 코드 (AUTH401-KAKAO_LOGIN_FAILED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "502", description = "카카오 서버 통신 실패 (AUTH502-KAKAO_UNAVAILABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<TokenResponse> kakaoLogin(KakaoLoginRequest request);

    @Operation(summary = "토큰 재발급",
            description = "리프레시 토큰으로 액세스·리프레시 토큰을 새로 발급합니다. "
                    + "사용한 리프레시 토큰은 즉시 폐기되므로(rotation) 응답의 새 리프레시 토큰으로 교체해야 합니다.")
    @ApiResponse(responseCode = "200", description = "재발급 성공")
    @ApiResponse(responseCode = "401",
            description = "만료(AUTH401-EXPIRED_REFRESH_TOKEN) 또는 이미 사용·로그아웃된 토큰(AUTH401-INVALID_REFRESH_TOKEN)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<TokenResponse> reissue(RefreshTokenRequest request);

    @Operation(summary = "로그아웃",
            description = "리프레시 토큰을 폐기합니다. 액세스 토큰은 블랙리스트를 두지 않으므로 만료될 때까지(기본 15분) 유효합니다.")
    @ApiResponse(responseCode = "204", description = "로그아웃 성공 (이미 만료된 토큰이어도 204)")
    @ApiResponse(responseCode = "401", description = "위조되거나 형식이 잘못된 토큰 (AUTH401-INVALID_REFRESH_TOKEN)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> logout(RefreshTokenRequest request);
}
