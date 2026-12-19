package com.sonchae.aicart.controller.specification;

import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.DraftCreateResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "AI 장바구니", description = "메뉴 재료를 우리 상품으로 찾아 담는 기능")
public interface AiCartDraftSpecification {

    @Operation(summary = "장바구니 초안 만들기",
            description = "요청 문장에서 메뉴를 찾아 (LLM) 메뉴마다 필요한 재료를 정하고, 상품 수가 가장 적게 담습니다 "
                    + "(완제품 → 여러 재료를 대신하는 양념·묶음 → 재료 하나짜리 상품 순).\n\n"
                    + "- 이미 판정해 둔 메뉴면 바로 DRAFTING 초안을 돌려줍니다\n"
                    + "- 처음 보는 메뉴면 몇 초 기다렸다가 PREPARING 초안(메뉴 이름만)을 돌려주고, 백그라운드에서 끝나면 알림"
                    + "(AI_CART_DRAFT_READY / AI_CART_DRAFT_FAILED, targetId = 초안 id)을 보냅니다. 알림을 누르면 초안 조회로\n"
                    + "- 알레르기는 내 알레르기(저장값)로 시작합니다. 문장에서 찾은 알레르기는 suggestedAllergenIds 로 돌려주기만 합니다 "
                    + "(선택 화면에 미리 체크 → 사용자가 적용하면 변경 요청의 SET_ALLERGIES)\n"
                    + "- 칸마다 추천 상품 하나만 담습니다. 다른 상품은 재료 후보 API(menuIngredientId)와 대신할 상품 API 로 봅니다\n"
                    + "- 요청 문장 해석은 매번 LLM 을 부릅니다")
    @ApiResponse(responseCode = "201", description = "생성 (DRAFTING 또는 PREPARING)")
    @ApiResponse(responseCode = "400", description = "message 가 비었거나 300자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "422", description = "문장에서 요리를 찾지 못함 (AICART422-NO_MENU) 또는 재료를 하나도 찾지 못함 (AICART422-NO_INGREDIENTS)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "LLM 응답 실패 (AICART503-LLM) 또는 LLM 설정 없음 (AICART503-LLM_CONFIG)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DraftCreateResponse> createDraft(@Parameter(hidden = true) Long userId, DraftCreateRequest request);

    @Operation(summary = "장바구니 초안 조회",
            description = "저장된 초안을 그대로 보여 줍니다 (다시 계산하지 않습니다).\n\n"
                    + "- menus[].ingredients: 메뉴에 필요한 재료와 구분(필수·취향·기본 조미료)·기준 — 담긴 상품의 근거\n"
                    + "- menus[].items: 담긴 상품. slotIds = 대신하는 재료, containedSlotIds = 들어 있어 빼도 되는 재료, "
                    + "grade = 판정 (AMBIGUOUS 면 비슷한 요리), originalDish = 원래 무슨 요리용인지\n"
                    + "- notices: 안내 문구 (text 를 그대로 보여 주면 된다)\n"
                    + "- PREPARING 이면 메뉴 이름만 있고, FAILED 면 새로 만들어야 합니다")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안, 이미 담았거나 버린 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DraftResponse> getDraft(@Parameter(hidden = true) Long userId,
                                           @Parameter(description = "초안 id", example = "1") Long draftId);

    @Operation(summary = "장바구니 초안 바꾸기",
            description = "변경을 순서대로 적용하고 다시 계산해 최신 초안을 돌려줍니다.\n\n"
                    + "- SET_SLOT_STATE: 집에 있음(HOME)·안 담음(OFF)·직접(DIY)·자동(AUTO)\n"
                    + "- SET_READY_MEAL_ALLOWED: \"직접 요리로\" 면 false (완제품을 빼고 양념·재료로 채움)\n"
                    + "- PIN / UNPIN: 그 칸을 고른 상품으로 고정 / 풀기. 고를 수 있는 상품은 그 칸의 재료 후보와 그 칸을 덮는 대신할 상품\n"
                    + "- SET_ALLERGIES: 이 대화의 알레르기를 통째로 바꿈. 고정한 상품이 걸리면 빼고 removedPinnedProductIds·notices 로 알림\n"
                    + "- version 은 마지막으로 본 초안의 version")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "값 오류, 변경에 필요한 칸이 비었거나 고를 수 없는 상품 (AICART400-INVALID_DRAFT_CHANGE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "그 사이에 바뀜 (AICART409-DRAFT_VERSION) 또는 준비 중·준비 실패 초안 (AICART409-DRAFT_NOT_READY)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "다시 계산에 필요한 LLM 응답 실패 (AICART503-LLM)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DraftResponse> updateDraft(@Parameter(hidden = true) Long userId,
                                              @Parameter(description = "초안 id", example = "1") Long draftId,
                                              DraftUpdateRequest request);

    @Operation(summary = "장바구니 초안 담기",
            description = "초안의 상품을 장바구니에 담고 초안을 끝냅니다 (이후 조회·변경은 404). 한 번에 담겨서 일부만 담기지 않고, "
                    + "두 번 눌러도 한 번만 담깁니다.\n\n"
                    + "- 초안 상품이 장바구니에 이미 있으면: onExisting 을 비워 보내면 409 (AICART409-CART_CONFLICT) 이고 "
                    + "details = [{ productId, productName, cartQuantity, draftQuantity }]. 사용자에게 \"더해서 담기 / 초안 수량으로 바꾸기\" 를 "
                    + "물은 뒤 onExisting=ADD 또는 REPLACE 로 다시 보냅니다\n"
                    + "- 같은 상품인지는 상품 id 로만 봅니다 (다른 햄이 장바구니에 있는 건 겹침이 아님)\n"
                    + "- 재고는 장바구니 담기와 같은 규칙 (담을 수량 ≤ 재고). 실제 차감은 결제에서\n"
                    + "- 응답은 장바구니 전체 (장바구니 조회와 같은 모양)")
    @ApiResponse(responseCode = "200", description = "담기 성공. 장바구니 전체")
    @ApiResponse(responseCode = "400", description = "version 누락",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안, 이미 담은 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "장바구니에 이미 있는 상품 (AICART409-CART_CONFLICT, details), 그 사이 바뀜 (AICART409-DRAFT_VERSION), "
            + "준비 중·실패 초안 (AICART409-DRAFT_NOT_READY), 재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "422", description = "담긴 상품이 없는 초안 (AICART422-EMPTY_DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartResponse> commitDraft(@Parameter(hidden = true) Long userId,
                                             @Parameter(description = "초안 id", example = "1") Long draftId,
                                             DraftCommitRequest request);
}
