package com.sonchae.aicart.controller.specification;

import com.sonchae.aicart.controller.dto.request.IngredientCandidateSearchRequest;
import com.sonchae.aicart.controller.dto.response.IngredientCandidatesResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "AI 장바구니", description = "메뉴 재료를 우리 상품으로 찾아 담는 기능")
public interface IngredientCandidateSpecification {

    @Operation(summary = "재료 하나의 후보 상품 — 소분류·검색어 직접 지정 (LLM 판정 없음, 측정·수동 검색용)",
            description = "소분류 중 하나이고 상품명(공백 무시)에 검색어 중 하나가 들어간 상품을 후보로 돌려줍니다. "
                    + "검색어를 비우면 소분류 전체입니다. 검색어가 있는데 소분류를 비웠거나 그 소분류에서 0개면, 과자·음료·영유아 소분류를 뺀 전체에서 다시 찾습니다. "
                    + "검색어와 소분류가 둘 다 비면 \"데이터에 없음\"(NOT_IN_CATALOG) 입니다.\n\n"
                    + "- 재고 0 은 빠집니다\n"
                    + "- allergies 를 보내면: 표시·원재료에 그 알레르기가 들어 있으면 빠집니다. "
                    + "알레르기 표시가 없는 상품은 (원재료가 한 가지여도) 없다고 장담할 수 없어 \"확인 필요\" 로 빠지고 그 수가 unconfirmedCount 에 담깁니다\n"
                    + "- 지원하지 않는 알레르기 이름은 unsupportedAllergies, 원재료로만 거른 것(참깨·들깨·아몬드·캐슈너트)은 rawOnlyAllergies 에 담깁니다\n"
                    + "- 정렬: 주원료 함량 높은 순 → 함량이 없으면 뒤로 → 이름 짧은 순 → 상품 id 순. 첫 페이지 맨 앞이 추천 상품\n"
                    + "- 후보가 없으면 status 로 이유를 알려줍니다\n"
                    + "- cursor: 첫 요청은 비우고, 이후에는 candidates.nextCursor 를 그대로 넘깁니다. 조건을 바꾸면 비우고 처음부터\n\n"
                    + "목록 파라미터는 같은 이름을 반복하거나(categoryIds=302&categoryIds=401) 쉼표로 이어 보냅니다.")
    @ApiResponse(responseCode = "200", description = "성공 (후보가 없어도 200, status 로 이유 표시)")
    @ApiResponse(responseCode = "400", description = "조건 오류 (목록 개수·길이, size 범위), cursor 형식 오류 (AICART400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<IngredientCandidatesResponse> getIngredientCandidates(IngredientCandidateSearchRequest request);
}
