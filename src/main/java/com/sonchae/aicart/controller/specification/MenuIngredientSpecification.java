package com.sonchae.aicart.controller.specification;

import com.sonchae.aicart.controller.dto.request.MenuIngredientCandidateRequest;
import com.sonchae.aicart.controller.dto.request.MenuIngredientsRequest;
import com.sonchae.aicart.controller.dto.response.IngredientCandidatesResponse;
import com.sonchae.aicart.controller.dto.response.MenuIngredientsResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "AI 장바구니", description = "메뉴 재료를 우리 상품으로 찾아 담는 기능")
public interface MenuIngredientSpecification {

    @Operation(summary = "메뉴의 재료 목록",
            description = "메뉴를 처음 물으면 LLM 이 재료와 검색 단서를 만들어 저장합니다 (수 초). 이후에는 저장된 결과를 바로 돌려줍니다. "
                    + "공백만 다른 메뉴 이름은 같은 메뉴입니다.\n\n"
                    + "- sold=false 인 재료는 우리 마트에 없는 재료입니다 (후보 조회 없이 \"없음\" 으로 표시). true 여도 후보 조회가 NOT_IN_CATALOG 일 수 있습니다\n"
                    + "- optional=true 는 취향 재료(추가 토핑·사리)입니다")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "menu 가 비었거나 50자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "422", description = "재료를 하나도 찾지 못함 (AICART422-NO_INGREDIENTS). 메뉴 이름이 아닐 수 있다",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "LLM 응답 실패 (AICART503-LLM) 또는 LLM 설정 없음 (AICART503-LLM_CONFIG)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<MenuIngredientsResponse> getMenuIngredients(MenuIngredientsRequest request);

    @Operation(summary = "메뉴 재료 하나의 후보 상품 (더보기)",
            description = "저장된 메뉴 재료의 소분류·검색어로 찾고, LLM 이 이 요리에 맞는지 판정한 상품만 돌려줍니다.\n\n"
                    + "- 판정은 (메뉴 재료, 상품) 마다 한 번 하고 저장합니다. 처음 조회는 판정 때문에 수 초 걸릴 수 있습니다\n"
                    + "- 재료를 대신하는 상품(GET /api/ai-cart/substitutes 의 완제품·일부)은 후보에서 빠집니다. "
                    + "그 판정이 아직 없으면 여기서 먼저 합니다 (메뉴당 처음 한 번)\n"
                    + "- 정렬: 대표 → 맞음 → 애매 → 주원료 함량 높은 순 → 이름 짧은 순 → 상품 id 순. 첫 페이지 맨 앞이 추천 상품\n"
                    + "- 재고 0 은 빠집니다\n"
                    + "- 알레르기: allergies 를 보내지 않으면 **내 알레르기(GET /api/users/me/allergens)** 로, 보내면 그것만으로 거릅니다 "
                    + "(\"이 대화에서만\", 빈 값이면 알레르기 없이). 어느 쪽인지는 allergySource, 거른 알레르기는 appliedAllergies\n"
                    + "- 거를 때: 표시·원재료에 그 알레르기가 들어 있으면 빠지고, 알레르기 표시가 없는 상품은 "
                    + "(원재료가 한 가지여도) 없다고 장담할 수 없어 \"확인 필요\" 로 빠지며 그 수가 unconfirmedCount 에 담깁니다\n"
                    + "- 후보가 다 빠지면 아직 판정하지 않은 다음 상품들을 판정해 다시 찾습니다 (한 요청에 최대 2번). "
                    + "그래도 없으면 status 로 이유를 알려주고, 같은 요청을 다시 보내면 이어서 판정합니다\n"
                    + "- cursor: 첫 요청은 비우고, 이후에는 candidates.nextCursor 를 그대로 넘깁니다. 조건을 바꾸면 비우고 처음부터")
    @ApiResponse(responseCode = "200", description = "성공 (후보가 없어도 200, status 로 이유 표시)")
    @ApiResponse(responseCode = "400", description = "조건 오류, cursor 형식 오류 (AICART400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "메뉴 재료 없음 (AICART404-MENU_INGREDIENT). 프롬프트가 바뀌어 다시 만들어졌을 수 있다 — 메뉴 재료를 다시 조회",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "LLM 응답 실패 (AICART503-LLM) 또는 LLM 설정 없음 (AICART503-LLM_CONFIG)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<IngredientCandidatesResponse> getMenuIngredientCandidates(
            @Parameter(hidden = true) Long userId,
            @Parameter(description = "메뉴 재료 id", example = "12") Long menuIngredientId,
            MenuIngredientCandidateRequest request);
}
