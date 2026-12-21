package com.sonchae.allergen.controller.specification;

import com.sonchae.allergen.controller.dto.request.UserDietUpdateRequest;
import com.sonchae.allergen.controller.dto.response.UserDietResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "알레르기", description = "알레르기 목록·내 알레르기")
public interface UserDietSpecification {

    @Operation(summary = "내 식단 설정 조회 (다이어트 중)",
            description = "마이페이지 건강 정보의 식단 설정입니다. 저장한 적 없으면 꺼짐(false)입니다. "
                    + "켜 두면 새 AI 장보기가 '열량 낮게'로 시작합니다 (같은 재료의 상품 중 100g당 열량 표시가 낮은 쪽을 고름)")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "탈퇴 등으로 회원이 없음 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UserDietResponse> getMyDiet(@Parameter(hidden = true) Long userId);

    @Operation(summary = "내 식단 설정 바꾸기 (다이어트 중 켜기·끄기)",
            description = "이미 만든 AI 장보기 초안은 바뀌지 않습니다 (초안은 SET_LOW_CALORIE 로 따로 바꿉니다). 바뀐 값을 돌려줍니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "lowCalorie 없음 (COMMON400)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "탈퇴 등으로 회원이 없음 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UserDietResponse> updateMyDiet(@Parameter(hidden = true) Long userId, UserDietUpdateRequest request);
}
