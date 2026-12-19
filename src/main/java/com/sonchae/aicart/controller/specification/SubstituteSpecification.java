package com.sonchae.aicart.controller.specification;

import com.sonchae.aicart.controller.dto.request.SubstitutesRequest;
import com.sonchae.aicart.controller.dto.response.SubstitutesResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "AI 장바구니", description = "메뉴 재료를 우리 상품으로 찾아 담는 기능")
public interface SubstituteSpecification {

    @Operation(summary = "메뉴의 재료를 대신할 수 있는 상품 (완제품·일부)",
            description = "이름에 메뉴 이름이 든 상품 중, LLM 이 이 메뉴의 재료를 대신한다고 판정한 상품입니다. "
                    + "재료 후보보다 먼저 부릅니다. 기본은 완제품 → 일부 조합 → 남은 재료 순으로 담고, 사용자가 직접 만들겠다고 하면 완제품을 빼고 일부 → 재료로 채웁니다.\n\n"
                    + "- 처음 묻는 메뉴면 재료 목록과 판정을 만들어 저장합니다 (수 초). 이후에는 저장된 판정을 바로 돌려줍니다\n"
                    + "- readyMeals(완제품): 이 상품으로 이 요리가 된다. 이름 짧은 순\n"
                    + "- partials(일부): 재료 두 가지 이상을 대신하는 양념·재료 묶음. 대신하는 재료가 많은 순 → 이름 짧은 순. "
                    + "coveredIngredientIds 를 뺀 나머지 재료만 후보를 찾으면 된다\n"
                    + "- 메뉴당 최대 90개 상품만 판정하므로 페이지를 나누지 않습니다\n"
                    + "- 재고 0, 알레르기가 든 상품은 뺍니다. 알레르기가 있는데 상품에 알레르기 표시가 없으면 \"확인 필요\" 로 빼고 "
                    + "unconfirmedCount 에 수만 알려 줍니다 (재료 후보와 같은 규칙)\n"
                    + "- allergies 를 보내지 않으면 내 알레르기(저장값), 보내면 그것만, 빈 값이면 알레르기 없이")
    @ApiResponse(responseCode = "200", description = "성공 (대신할 상품이 없으면 빈 목록)")
    @ApiResponse(responseCode = "400", description = "menu 가 비었거나 50자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "422", description = "재료를 하나도 찾지 못함 (AICART422-NO_INGREDIENTS). 메뉴 이름이 아닐 수 있다",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "LLM 응답 실패 (AICART503-LLM) 또는 LLM 설정 없음 (AICART503-LLM_CONFIG)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<SubstitutesResponse> getSubstitutes(@Parameter(hidden = true) Long userId, SubstitutesRequest request);
}
