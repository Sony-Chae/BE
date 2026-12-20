package com.sonchae.aicart.controller.specification;

import com.sonchae.aicart.controller.dto.response.CartAllergyCheckResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "AI 장바구니", description = "메뉴 재료를 우리 상품으로 찾아 담는 기능")
public interface CartAllergyCheckSpecification {

    @Operation(summary = "내 장바구니 알레르기 검사",
            description = "실제 장바구니 상품을 내가 저장한 알레르기로 판정합니다. LLM 을 부르지 않습니다.\n\n"
                    + "- 판정은 AI 장보기 후보 거르기와 같습니다: 표시·원재료에 걸리면 PRESENT, 표시가 있고 안 걸리면 ABSENT, "
                    + "표시가 없으면 UNCONFIRMED (없다고 장담 못 함)\n"
                    + "- PRESENT 는 걸린 알레르기와 근거 (LABEL 표시 / RAW 원재료, 낱말) 를 같이 줍니다\n"
                    + "- 저장한 알레르기가 없으면 allergens 가 비고 모두 ABSENT 입니다 (화면은 알레르기를 먼저 고르게 한다)\n"
                    + "- 다른 상품으로 바꾸기는 하지 않습니다")
    @ApiResponse(responseCode = "200", description = "검사 성공")
    ResponseEntity<CartAllergyCheckResponse> checkCartAllergies(@Parameter(hidden = true) Long userId);
}
