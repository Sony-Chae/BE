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
}
