package com.sonchae.aicart.controller.specification;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.aicart.controller.dto.response.DraftHistoryResponse;
import com.sonchae.aicart.controller.dto.request.DraftHistoryRequest;
import com.sonchae.aicart.controller.dto.request.ChatMessageRequest;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.ChatReplyResponse;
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

    @Operation(summary = "AI 장보기 내역", description = "내 초안을 최신순으로 돌려줍니다 (커서 무한스크롤).\n\n"
            + "- 준비 중·작성 중·장바구니에 담음만. 준비 실패·버린 초안은 없습니다\n"
            + "- 작성 중(DRAFTING)인 초안만 GET /api/ai-cart/drafts/{draftId} 로 이어서 고칠 수 있습니다\n"
            + "- message 는 초안을 만든 요청 문장 (2026-12-21 전에 만든 초안은 null)\n"
            + "- amount 는 담긴 상품의 지금 판매가 × 수량 합 (표시용)")
    @ApiResponse(responseCode = "200", description = "조회 성공")
    @ApiResponse(responseCode = "400", description = "cursor·size 오류 (AICART400-INVALID_CURSOR)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<DraftHistoryResponse>> getDraftHistory(@Parameter(hidden = true) Long userId, DraftHistoryRequest request);

    @Operation(summary = "장바구니 초안 만들기",
            description = "요청 문장에서 메뉴를 찾아 (LLM) 메뉴마다 필요한 재료를 정하고, 상품 수가 가장 적게 담습니다 "
                    + "(완제품 → 여러 재료를 대신하는 양념·묶음 → 재료 하나짜리 상품 순).\n\n"
                    + "- 이미 판정해 둔 메뉴면 바로 DRAFTING 초안을 돌려줍니다\n"
                    + "- 처음 보는 메뉴면 몇 초 기다렸다가 PREPARING 초안(메뉴 이름만)을 돌려주고, 백그라운드에서 끝나면 알림"
                    + "(AI_CART_DRAFT_READY / AI_CART_DRAFT_FAILED, targetId = 초안 id)을 보냅니다. 알림을 누르면 초안 조회로\n"
                    + "- 알레르기는 내 알레르기(저장값)로 시작합니다. 문장에서 찾은 알레르기는 suggestedAllergenIds 로 돌려주기만 합니다 "
                    + "(선택 화면에 미리 체크 → 사용자가 적용하면 변경 요청의 SET_ALLERGIES)\n"
                    + "- 칸마다 추천 상품 하나만 담습니다. 다른 상품은 재료 후보 API(menuIngredientId)와 대신할 상품 API 로 봅니다\n"
                    + "- 요리와 함께 말한 재료 조건 (\"김치는 집에 있어\", \"채소는 안 먹어\", \"직접 만들 거야\") 은 재료 목록이 나온 뒤 대화와 같은 동작 고르기 "
                    + "(LLM 1번, 조건이 있을 때만) 로 칸에 적용하고 묻지 않습니다. 안내 AT_HOME·EXCLUDED 로 알려 줍니다. 조건 적용이 실패해도 장바구니는 꾸립니다\n"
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
                    + "- SET_READY_MEAL_ALLOWED: \"직접 요리로\" 면 false (완제품을 빼고 양념·재료로 채움, 고른 상품은 유지). "
                    + "\"완제품으로\" 면 true (쓸 수 있는 완제품이 있으면 고른 상품도 모두 빼고 완제품으로 다시 꾸림)\n"
                    + "- PIN / UNPIN: 그 칸을 고른 상품으로 고정 / 풀기. 고를 수 있는 상품은 그 칸의 재료 후보와 그 칸을 덮는 대신할 상품. "
                    + "원래 상품은 빠지고, 원래 상품이 덮던 칸 중 새 상품이 안 덮는 칸은 채우지 않고 안 담음(OFF)\n"
                    + "- RESET_MENU: 처음 추천으로 되돌리기. 고정을 모두 풀고 칸 상태를 처음 값으로 돌린 뒤 다시 꾸림 (알레르기는 그대로)\n"
                    + "- REMOVE_ITEM: 담긴 상품 빼기. 그 상품만 덮던 칸은 안 담음(OFF) 이 되고 다른 상품으로 다시 채우지 않음\n"
                    + "- SET_ALLERGIES: 이 대화의 알레르기를 통째로 바꿈. 걸리는 상품은 빼고 removedItems(ALLERGY)·notices 로 알림\n"
                    + "- SET_LOW_CALORIE: 열량 낮게 (다이어트 중) 켜기·끄기. 같은 재료의 상품 중 100g당 열량 표시(kcalPer100)가 낮은 쪽을 고름. "
                    + "열량이 둘 다 있는 상품끼리만, 판정 등급이 같을 때만 견줌. 값이 바뀌면 직접 고른 상품·칸 상태는 두고 나머지를 다시 고름. "
                    + "새 초안은 내 식단 설정(GET /api/users/me/diet)으로 시작\n"
                    + "- 다시 계산은 담긴 상품을 그대로 두고 비게 된 칸만 채움 (완제품은 쓰지 않음). 완제품 켜기·끄기, RESET_MENU 만 처음부터 다시 꾸림\n"
                    + "- 빠진 상품은 removedItems 에 이유와 함께, 새로 담긴 상품은 addedProductIds\n"
                    + "- version 은 마지막으로 본 초안의 version")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "400", description = "값 오류, 변경에 필요한 칸이 비었거나 고를 수 없는 상품 (AICART400-INVALID_DRAFT_CHANGE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "그 사이에 바뀜 (AICART409-DRAFT_VERSION) 또는 준비 중·준비 실패 초안 (AICART409-DRAFT_NOT_READY), 결제한 초안 (AICART409-DRAFT_PAID)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "다시 계산에 필요한 LLM 응답 실패 (AICART503-LLM)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DraftResponse> updateDraft(@Parameter(hidden = true) Long userId,
                                              @Parameter(description = "초안 id", example = "1") Long draftId,
                                              DraftUpdateRequest request);

    @Operation(summary = "대화로 장바구니 바꾸기·묻기",
            description = "사용자 말 한 마디에서 LLM 이 서버가 할 수 있는 동작과 대상 이름을 고르고 (1번), 서버 코드가 지금 장바구니와 맞춰 "
                    + "PATCH 와 같은 규칙으로 바꿉니다. 대화 내용은 저장하지 않습니다.\n\n"
                    + "- 동작: EXCLUDE(재료 빼기 = 칸 OFF) · HAVE(집에 있음 = HOME) · INCLUDE(다시 넣기 = AUTO) · READY_MEAL · COOK_MYSELF · RESET · "
                    + "ALLERGY(알레르기 추가, 이름을 23종으로) · ALTERNATIVES(다른 상품 보기, 바꾸지 않음) · BY_INGREDIENT(묶음을 재료별로 보기, 바꾸지 않음) · PAY(결제 안내, 바꾸지 않음) · "
                    + "NEW_MENU(다른 요리, 바꾸지 않음) · UNSUPPORTED(인분·예산 등)\n"
                    + "- PAY 면 payment 에 지갑 잔액·필요한 금액(상품 + 배송비, 쿠폰 전)을 돌려준다. 결제는 사용자가 확인한 뒤 화면이 담기 → 주문서로 (LLM 은 결제하지 않는다)\n"
                    + "- 재료 이름은 지금 장바구니 칸 이름과 같아야 합니다. 없는 이름은 missing\n"
                    + "- 바로 적용 / 물어보기: 고른 재료 이름이 사용자 말에 그대로 있으면 바로 적용 (draft). LLM 이 넓은 말을 풀어 고른 재료가 있거나 "
                    + "(\"채소 빼줘\" → 양파·대파), LLM 이 짐작했다고 표시한 동작(unsure)이 장바구니를 바꾸면, 직접 고른 상품이 있는데 완제품으로 바꾸면 바꾸지 않고 pendingChanges 를 돌려줍니다. "
                    + "사용자가 확인하면 그 목록을 그대로 PATCH\n"
                    + "- 이미 완제품이 담겼는데 완제품으로, 완제품이 없는데 직접 요리로, 이미 뺀 재료를 빼기 등은 UNCHANGED (바꾸지 않음)\n"
                    + "- 동작을 고르면 답 문장은 화면이 actions·draft 로 만든다\n"
                    + "- 고를 동작이 없거나 UNSUPPORTED 뿐이면 (질문·잡담·할 수 없는 요청) LLM 이 장바구니·재료 조회 도구(읽기 전용)를 보고 답 문장을 써서 answer 로 "
                    + "돌려준다 (LLM 2번 안팎). 장바구니는 바꾸지 않는다. 답하기에 실패하면 answer 가 null 이고 화면이 안내 문장을 보여 준다")
    @ApiResponse(responseCode = "200", description = "동작 처리 결과. 바로 적용했으면 draft, 물어봐야 하면 pendingChanges, 질문이면 answer")
    @ApiResponse(responseCode = "400", description = "version·message 누락, 300자 초과",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안, 지운 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "그 사이에 바뀜 (AICART409-DRAFT_VERSION) 또는 준비 중·준비 실패 초안 (AICART409-DRAFT_NOT_READY), 결제한 초안 (AICART409-DRAFT_PAID)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "LLM 응답 실패 (AICART503-LLM)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ChatReplyResponse> sendMessage(@Parameter(hidden = true) Long userId,
                                                  @Parameter(description = "초안 id", example = "1") Long draftId,
                                                  ChatMessageRequest request);

    @Operation(summary = "장바구니 초안 복제",
            description = "같은 내용의 새 초안(작성 중)을 만듭니다 — 메뉴·재료 상태·담긴 상품·알레르기·요청 문장을 그대로 옮깁니다. "
                    + "LLM 을 부르지 않습니다. 결제한 초안은 바꿀 수 없어 (AICART409-DRAFT_PAID), 복제본에서 고칩니다. "
                    + "복제본은 결제 전입니다 (paidOrderId 없음)")
    @ApiResponse(responseCode = "201", description = "복제본 초안")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안, 지운 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "준비 중·준비 실패 초안 (AICART409-DRAFT_NOT_READY)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<DraftResponse> copyDraft(@Parameter(hidden = true) Long userId,
                                            @Parameter(description = "복제할 초안 id", example = "1") Long draftId);

    @Operation(summary = "장바구니 초안 지우기 (내역에서 삭제)",
            description = "작성 중·담은 초안을 내역에서 지웁니다. 지운 초안은 내역·조회에 나오지 않습니다 (이후 404). "
                    + "이미 장바구니에 담은 상품은 그대로 둡니다. 준비 중인 초안은 지울 수 없습니다 (404)")
    @ApiResponse(responseCode = "204", description = "지움")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "없거나 남의 초안, 준비 중·이미 지운 초안 (AICART404-DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> deleteDraft(@Parameter(hidden = true) Long userId,
                                     @Parameter(description = "초안 id", example = "1") Long draftId);

    @Operation(summary = "장바구니 초안 담기",
            description = "초안의 상품을 장바구니에 담고 초안을 담음(COMMITTED)으로 바꿉니다. 한 번에 담겨서 일부만 담기지 않고, "
                    + "두 번 눌러도 한 번만 담깁니다 (담으면 버전이 오릅니다).\n\n"
                    + "- 담은 뒤에도 초안을 조회·변경할 수 있고 (변경하면 작성 중으로 돌아감) 다시 담을 수 있습니다\n"
                    + "- mode: 장바구니에 같은 요리로 담아 둔 상품이 있을 때. ADD(기본) 는 그대로 두고 더 담고, REPLACE 는 그 상품을 빼고 "
                    + "이 초안으로 바꿉니다 (다른 요리도 쓰는 상품은 남김). 같은 요리는 요리 이름 키로 봅니다 (다른 초안이 담은 것 포함)\n"
                    + "- 담은 상품마다 그 요리를 남깁니다 (장바구니 응답의 aiCartMenus). 두 요리가 같은 상품을 쓰면 요리가 둘이 됩니다\n"
                    + "- 초안 상품이 장바구니에 이미 있으면 묻지 않고 그 상품에 요리를 더합니다. 수량은 더하지 않고, "
                    + "초안 수량보다 적을 때만 초안 수량으로 올립니다\n"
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
    @ApiResponse(responseCode = "409", description = "그 사이 바뀜 (AICART409-DRAFT_VERSION), "
            + "준비 중·실패 초안 (AICART409-DRAFT_NOT_READY), 결제한 초안 (AICART409-DRAFT_PAID), 재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "422", description = "담긴 상품이 없는 초안 (AICART422-EMPTY_DRAFT)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartResponse> commitDraft(@Parameter(hidden = true) Long userId,
                                             @Parameter(description = "초안 id", example = "1") Long draftId,
                                             DraftCommitRequest request);
}
