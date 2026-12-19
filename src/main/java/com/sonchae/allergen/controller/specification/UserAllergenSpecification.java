package com.sonchae.allergen.controller.specification;

import com.sonchae.allergen.controller.dto.request.UserAllergensUpdateRequest;
import com.sonchae.allergen.controller.dto.response.UserAllergensResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "알레르기", description = "알레르기 목록·내 알레르기")
public interface UserAllergenSpecification {

    @Operation(summary = "내 알레르기 조회", description = "온보딩·마이페이지에서 저장한 알레르기입니다. 저장한 적 없으면 빈 목록입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "탈퇴 등으로 회원이 없음 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UserAllergensResponse> getMyAllergens(@Parameter(hidden = true) Long userId);

    @Operation(summary = "내 알레르기 바꾸기",
            description = """
                    보낸 목록으로 통째로 바꿉니다. 추가·삭제를 따로 부르지 않고, 선택 화면에서 체크된 그대로 보냅니다.

                    - 빈 배열이면 모두 해제
                    - 같은 id 를 여러 번 보내도 하나로 저장
                    - 바뀐 뒤 목록을 돌려줍니다
                    """)
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "allergenIds 없음 (COMMON400), 없는 알레르기 id (ALLERGEN400-UNKNOWN)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "토큰 없음·만료·위조 (AUTH401-*)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "탈퇴 등으로 회원이 없음 (USER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<UserAllergensResponse> updateMyAllergens(@Parameter(hidden = true) Long userId,
                                                            UserAllergensUpdateRequest request);
}
