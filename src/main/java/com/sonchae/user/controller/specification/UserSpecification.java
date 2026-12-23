package com.sonchae.user.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.user.controller.dto.response.UserResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "회원", description = "회원 정보 API")
public interface UserSpecification {

    @Operation(summary = "내 정보 조회", description = "액세스 토큰의 회원 정보를 반환합니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "탈퇴 등으로 회원이 없음 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UserResponse> getMe(Long userId);

    @Operation(summary = "회원 탈퇴",
            description = "회원의 개인정보를 지우고 refreshToken 쿠키를 삭제(Max-Age=0)합니다. 되돌릴 수 없습니다.\n\n"
                    + "- 장바구니, AI 장보기 내역, 알레르기·식단 설정, 알림, 재입고 신청, 최근 검색어는 삭제됩니다.\n"
                    + "- 주문·결제·잔액·쿠폰 이력은 거래 기록으로 남지만, 남은 잔액과 쿠폰은 더 쓸 수 없습니다.\n"
                    + "- 같은 카카오 계정으로 다시 로그인하면 새 회원으로 가입됩니다.\n"
                    + "- 쿠키가 지워지려면 프론트가 `withCredentials: true` 로 호출해야 합니다.\n"
                    + "- 이미 발급된 액세스 토큰은 만료(기본 15분)까지 유효하므로 프론트는 메모리에서 버려야 합니다.")
    @ApiResponse(responseCode = "204", description = "탈퇴 성공")
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "이미 탈퇴했거나 없는 회원 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> withdraw(Long userId);
}
