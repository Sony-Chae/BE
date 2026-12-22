package com.sonchae.aicart.service;

import static org.mockito.ArgumentMatchers.anyList;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.allergen.constants.AllergenSource;
import com.sonchae.allergen.controller.dto.request.UserDietUpdateRequest;
import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.controller.dto.request.DraftHistoryRequest;
import com.sonchae.aicart.controller.dto.response.DraftHistoryResponse;
import com.sonchae.aicart.controller.dto.response.CartAllergyMatchResponse;
import com.sonchae.aicart.controller.dto.response.CartAllergyItemResponse;
import com.sonchae.aicart.controller.dto.response.CartAllergyCheckResponse;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonchae.aicart.constants.DraftChangeType;
import com.sonchae.aicart.controller.dto.response.DraftReadyMealResponse;
import com.sonchae.aicart.constants.DraftCommitMode;
import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftRemovalReason;
import com.sonchae.aicart.constants.DraftNoticeType;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.IngredientType;
import com.sonchae.aicart.controller.dto.request.DraftChangeRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.DraftIngredientResponse;
import com.sonchae.aicart.controller.dto.response.DraftItemResponse;
import com.sonchae.aicart.controller.dto.response.DraftMenuResponse;
import com.sonchae.aicart.controller.dto.response.DraftNoticeResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.domain.MenuFitJudgement;
import com.sonchae.aicart.domain.DraftChange;
import com.sonchae.aicart.domain.DraftRemoval;
import com.sonchae.aicart.domain.DraftResult;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.aicart.domain.DraftView.ItemView;
import com.sonchae.aicart.domain.DraftView.MenuView;
import com.sonchae.aicart.domain.DraftView.SlotView;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.constants.ChatActionStatus;
import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.controller.dto.request.ChatMessageRequest;
import com.sonchae.aicart.controller.dto.response.ChatPaymentResponse;
import com.sonchae.aicart.controller.dto.response.ChatReplyResponse;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.response.ChatActionResultResponse;
import com.sonchae.aicart.llm.LlmReply;
import static org.mockito.ArgumentMatchers.eq;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.FitJudgementPrompt;
import com.sonchae.aicart.llm.MenuFitPrompt;
import com.sonchae.aicart.llm.MenuIngredientDraft;
import com.sonchae.aicart.llm.MenuIngredientPrompt;
import com.sonchae.aicart.llm.SubstitutePrompt;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.cart.controller.dto.response.CartItemAiMenuResponse;
import com.sonchae.cart.controller.dto.response.CartItemResponse;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import com.sonchae.payment.service.PaymentService;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/**
 * 초안: 만들기, 조건 바꾸기 → 다시 계산 → 저장. 실제 테스트 DB, LLM 은 부르지 않는다 (재료·대신할 상품은 저장본, 적합도는 가짜).
 * 메뉴: 햄·소시지·고추장·고춧가루 (+ 취향 라면사리). 완제품은 우유, 양념(고추장·고춧가루), 모듬햄(햄·소시지).
 */
@SpringBootTest
@DisplayName("AI 장바구니 초안")
class AiCartDraftServiceTest {

    private static final String MENU = "테스트전골";
    private static final String REPORT_PREFIX = "TEST-DRAFT-";
    private static final String PROVIDER_ID = "test-ai-cart-draft";
    private static final long MILK = 2L;

    @Autowired AiCartDraftService draftService;
    @Autowired AiCartResultStore store;
    @Autowired JdbcTemplate jdbc;
    @Autowired AiCartDraftCommitService commitService;
    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired com.sonchae.allergen.service.UserDietService userDietService;
    @MockitoBean AiCartLlmClient llmClient;
    @MockitoBean FitJudgementService fitJudgementService;
    @Autowired AiCartChatService chatService;
    @Autowired CartAllergyCheckService cartAllergyCheckService;
    @Autowired AiCartDraftHistoryService historyService;
    @Autowired AiCartDraftStore draftStore;
    @Autowired AiCartDraftCopyService copyService;

    private Long userId;
    private Long otherUserId;
    private Map<String, Long> ingredientIds;
    private Map<String, Long> productIds;

    @BeforeEach
    void setUp() {
        cleanUp();
        userId = user(PROVIDER_ID);
        otherUserId = user(PROVIDER_ID + "-other");
        store.replaceMenuIngredients(MENU, MENU, List.of(
                draft("테스트햄", 302L, false), draft("테스트소시지", 302L, false), draft("테스트고추장", 502L, false),
                draft("테스트고춧가루", 503L, false), draft("테스트라면사리", 402L, true)),
                MenuIngredientPrompt.VERSION, "test-model");
        ingredientIds = store.findMenuIngredients(MENU, MenuIngredientPrompt.VERSION).stream()
                .collect(Collectors.toMap(MenuIngredient::ingredient, MenuIngredient::id));

        productIds = new LinkedHashMap<>();
        product("테스트전골", 401L, "우유, 대두");
        product("테스트전골양념", 502L, "대두");
        product("테스트전골모듬햄", 302L, "대두, 돼지고기");
        product("테스트햄A", 302L, "돼지고기");
        product("테스트소시지", 302L, "우유, 돼지고기");
        product("테스트소시지B", 302L, "돼지고기");
        product("테스트고추장A", 502L, "대두");
        product("테스트고춧가루A", 503L, "없음");
        store.saveSubstitutes(MENU, Map.of(
                productIds.get("테스트전골"), Substitute.of(SubstituteKind.READY_MEAL, ids("테스트햄", "테스트소시지", "테스트고추장", "테스트고춧가루")),
                productIds.get("테스트전골양념"), Substitute.of(SubstituteKind.PARTIAL, ids("테스트고추장", "테스트고춧가루")),
                productIds.get("테스트전골모듬햄"), Substitute.of(SubstituteKind.PARTIAL, ids("테스트햄", "테스트소시지"))),
                SubstitutePrompt.VERSION, "test-model");
        // 이름에 메뉴 이름이 든 상품 3개는 메뉴 적합 확인을 이미 통과했다 (LLM 을 부르지 않게)
        store.saveMenuFits(MENU, Map.of(productIds.get("테스트전골"), MenuFitJudgement.of(MenuFit.MATCH), productIds.get("테스트전골양념"), MenuFitJudgement.of(MenuFit.MATCH),
                productIds.get("테스트전골모듬햄"), MenuFitJudgement.of(MenuFit.MATCH)), MenuFitPrompt.VERSION, "test-model");

        when(fitJudgementService.findGrades(any())).thenAnswer(inv ->
                store.findFitGrades(inv.<MenuIngredient>getArgument(0).id(), FitJudgementPrompt.VERSION));
        when(fitJudgementService.judge(any(), any())).thenAnswer(inv -> {
            MenuIngredient ingredient = inv.getArgument(0);
            Map<Long, FitGrade> grades = new HashMap<>();
            inv.<List<IngredientCandidateRow>>getArgument(1).forEach(p -> grades.put(p.getId(), FitGrade.REPRESENTATIVE));
            store.saveFitGrades(ingredient.id(), grades, FitJudgementPrompt.VERSION, "test-model");
            return store.findFitGrades(ingredient.id(), FitJudgementPrompt.VERSION);
        });
    }

    @AfterEach
    void cleanUp() {
        String users = "(SELECT id FROM users WHERE provider_id LIKE '" + PROVIDER_ID + "%')";
        jdbc.update("DELETE FROM cart_item WHERE user_id IN " + users);
        jdbc.update("DELETE FROM user_diet WHERE user_id IN " + users);
        jdbc.update("DELETE FROM order_payment WHERE order_id IN (SELECT id FROM orders WHERE user_id IN " + users + ")");
        jdbc.update("DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE user_id IN " + users + ")");
        jdbc.update("DELETE FROM orders WHERE user_id IN " + users);
        jdbc.update("DELETE FROM wallet_ledger WHERE user_id IN " + users);
        jdbc.update("DELETE FROM wallet WHERE user_id IN " + users);
        jdbc.update("DELETE d FROM ai_cart_draft d JOIN users u ON u.id = d.user_id WHERE u.provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE a FROM user_allergen a JOIN users u ON u.id = a.user_id WHERE u.provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE FROM users WHERE provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE f FROM ai_fit_judgement f JOIN ai_menu_ingredient i ON i.id = f.menu_ingredient_id WHERE i.menu_key = ?", MENU);
        jdbc.update("DELETE f FROM ai_fit_judgement f JOIN ai_menu_ingredient i ON i.id = f.menu_ingredient_id WHERE i.menu_key LIKE ?", MENU + "+%");
        jdbc.update("DELETE FROM ai_menu_ingredient WHERE menu_key LIKE ?", MENU + "+%");
        jdbc.update("DELETE FROM ai_substitute WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu_fit WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu_ingredient WHERE menu_key = ?", MENU);
        jdbc.update("DELETE s FROM stock s JOIN product p ON p.id = s.product_id WHERE p.report_no LIKE ?", REPORT_PREFIX + "%");
        jdbc.update("DELETE FROM product WHERE report_no LIKE ?", REPORT_PREFIX + "%");
    }

    @Test
    @DisplayName("만들면 완제품은 담지 않고 묶음 → 낱개로 꾸린다. 완제품은 목록으로만 준다. 취향 재료는 안 담음으로 시작한다")
    void 만들면_묶음으로_꾸린다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        DraftView view = draftService.get(userId, draftId);

        MenuView menu = view.menus().getFirst();
        assertThat(view.version()).isEqualTo(1L);
        assertThat(itemNames(menu)).containsExactly("테스트전골양념", "테스트전골모듬햄");
        assertThat(menu.items()).extracting(ItemView::kind).containsOnly(DraftItemKind.PARTIAL);
        assertThat(slot(menu, "테스트라면사리").state()).isEqualTo(SlotState.OFF);
        assertEverySlotCoveredOrUncovered(menu);
        verify(llmClient, never()).complete(anyString(), anyString(), anyString(), anyInt());
        verify(fitJudgementService, never()).judge(any(), any()); // 묶음 둘이 다 덮으면 단일 재료 판정 0번
        assertThat(draftService.getDraft(userId, draftId).menus().getFirst().readyMeals())
                .extracting(DraftReadyMealResponse::name, DraftReadyMealResponse::ingredients, DraftReadyMealResponse::inDraft)
                .containsExactly(tuple("테스트전골", List.of("테스트햄", "테스트소시지", "테스트고추장", "테스트고춧가루"), false));
    }

    @Test
    @DisplayName("메뉴와 일치하는 대신할 상품이 있으면 애매한 상품은 자동으로 담지 않는다 (애매한 완제품 대신 일치하는 양념 + 모듬햄)")
    void 일치가_있으면_애매는_안_담는다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS' WHERE menu_key = ? AND product_id = ?", MENU, productIds.get("테스트전골"));

        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        assertThat(itemNames(view.menus().getFirst())).containsExactly("테스트전골양념", "테스트전골모듬햄");
    }

    @Test
    @DisplayName("일치하는 대신할 상품이 없으면 애매한 묶음을 담는다 (완제품은 애매해도 담지 않는다)")
    void 일치가_없으면_애매를_담는다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS' WHERE menu_key = ?", MENU);

        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        assertThat(itemNames(view.menus().getFirst())).containsExactly("테스트전골양념", "테스트전골모듬햄");
    }

    @Test
    @DisplayName("회원 알레르기를 복사해 쓴다: 우유면 완제품 대신 양념 + 모듬햄")
    void 회원_알레르기를_복사한다() {
        jdbc.update("INSERT INTO user_allergen (user_id, allergen_id) VALUES (?, ?)", userId, MILK);

        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        assertThat(view.allergenIds()).containsExactly(MILK);
        assertThat(itemNames(view.menus().getFirst())).containsExactly("테스트전골양념", "테스트전골모듬햄");
        verify(fitJudgementService, never()).judge(any(), any()); // 일부 둘이 다 덮으면 판정 0번
    }

    @Test
    @DisplayName("직접 할거야: 완제품을 빼고 다시 덮는다. 버전이 오른다")
    void 직접_할거야() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();

        DraftResult result = draftService.apply(userId, draftId, 1L,
                List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        assertThat(result.view().version()).isEqualTo(2L);
        assertThat(itemNames(result.view().menus().getFirst())).containsExactly("테스트전골양념", "테스트전골모듬햄");
    }

    @Test
    @DisplayName("집에 있음 칸은 덮지 않고, 직접 칸은 그 칸을 품은 상품 대신 단일 재료로 덮는다")
    void 집에_있음과_직접() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();

        DraftResult result = draftService.apply(userId, draftId, 1L, List.of(
                DraftChange.setReadyMealAllowed(before.draftMenuId(), false),
                DraftChange.setSlotState(slot(before, "테스트햄").slotId(), SlotState.HOME),
                DraftChange.setSlotState(slot(before, "테스트소시지").slotId(), SlotState.DIY)));

        MenuView menu = result.view().menus().getFirst();
        assertThat(itemNames(menu)).containsExactly("테스트전골양념", "테스트소시지");
        assertThat(slot(menu, "테스트햄").state()).isEqualTo(SlotState.HOME);
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("고정한 상품은 다른 조건을 바꿔 다시 계산해도 남는다")
    void 고정한_상품은_남는다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        Long sausageSlot = slot(before, "테스트소시지").slotId();

        draftService.apply(userId, draftId, 1L, List.of(DraftChange.pin(sausageSlot, productIds.get("테스트소시지B"))));
        DraftResult result = draftService.apply(userId, draftId, 2L,
                List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        MenuView menu = result.view().menus().getFirst();
        ItemView pinned = item(menu, "테스트소시지B");
        assertThat(pinned.pinned()).isTrue();
        assertThat(pinned.slotIds()).containsExactly(sausageSlot);
        assertThat(slot(menu, "테스트소시지").state()).isEqualTo(SlotState.PINNED);
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("바꾸기: 지목한 상품만 빠지고 손대지 않은 상품은 그대로. 원래 상품이 덮던 칸 중 새 상품이 안 덮는 칸은 채우지 않고 빠진 재료(안 담음)")
    void 바꾸기로_빈_칸은_빠진_재료() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        // 모듬햄(햄·소시지) 을 소시지B 로 바꾸면 모듬햄이 빠지고 햄 칸은 비운 채 안 담음
        DraftResult swapped = draftService.apply(userId, draftId, 2L,
                List.of(DraftChange.pin(slot(before, "테스트소시지").slotId(), productIds.get("테스트소시지B"))));

        MenuView menu = swapped.view().menus().getFirst();
        assertThat(itemNames(menu)).containsExactlyInAnyOrder("테스트전골양념", "테스트소시지B");
        assertThat(slot(menu, "테스트햄").state()).isEqualTo(SlotState.OFF);
        assertThat(swapped.removals()).extracting(DraftRemoval::productId, DraftRemoval::reason)
                .containsExactly(tuple(productIds.get("테스트전골모듬햄"), DraftRemovalReason.SWAPPED));
        assertThat(swapped.addedProductIds()).containsExactly(productIds.get("테스트소시지B"));
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("빠진 재료를 다시 담으면 다른 상품은 그대로이고, 고정 상품과 덜 겹치는 단일 재료로 채운다")
    void 다시_담아도_다른_상품은_그대로() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));
        draftService.apply(userId, draftId, 2L,
                List.of(DraftChange.pin(slot(before, "테스트소시지").slotId(), productIds.get("테스트소시지B"))));

        DraftResult back = draftService.apply(userId, draftId, 3L,
                List.of(DraftChange.setSlotState(slot(before, "테스트햄").slotId(), SlotState.AUTO)));

        MenuView menu = back.view().menus().getFirst();
        assertThat(itemNames(menu)).containsExactlyInAnyOrder("테스트전골양념", "테스트소시지B", "테스트햄A");
        assertThat(back.removals()).isEmpty();
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("상품 빼기: 그 상품만 덮던 칸은 안 담음이 되고 다시 채우지 않는다. 빠진 이유는 REQUESTED")
    void 상품_빼기와_빠진_이유() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        DraftResult removed = draftService.apply(userId, draftId, 2L, List.of(DraftChange.removeItem(productIds.get("테스트전골모듬햄"))));

        MenuView menu = removed.view().menus().getFirst();
        assertThat(itemNames(menu)).containsExactly("테스트전골양념");
        assertThat(slot(menu, "테스트햄").state()).isEqualTo(SlotState.OFF);
        assertThat(slot(menu, "테스트소시지").state()).isEqualTo(SlotState.OFF);
        assertThat(removed.removals()).extracting(DraftRemoval::productId, DraftRemoval::reason)
                .containsExactly(tuple(productIds.get("테스트전골모듬햄"), DraftRemovalReason.REQUESTED));
        assertThat(removed.addedProductIds()).isEmpty();
    }

    /** 대화 한 마디: LLM 답 (동작 JSON) 만 정해 두고 나머지 (파싱·검증·적용) 는 실제로 */
    private ChatReplyResponse chat(Long draftId, long version, String message, String actionsJson) {
        given(llmClient.complete(eq("chat-action"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"actions\": " + actionsJson + "}", 0, 0));
        return chatService.reply(userId, draftId, new ChatMessageRequest(version, message));
    }

    private static List<ChatActionStatus> statuses(ChatReplyResponse reply) {
        return reply.actions().stream().map(ChatActionResultResponse::status).toList();
    }

    @Test
    @DisplayName("대화: 직접 요리로는 더 담은 완제품만 뺀다 (재료는 그대로). 완제품이 없으면 바꾸지 않는다")
    void 대화_직접_요리로() {
        Long draftId = draftService.create(userId, List.of(MENU));
        Long menuId = draftService.get(userId, draftId).menus().getFirst().draftMenuId();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.addReadyMeal(menuId, productIds.get("테스트전골"))));

        ChatReplyResponse reply = chat(draftId, 2L, "직접 끓일래", "[{\"type\": \"COOK_MYSELF\"}]");
        assertThat(reply.draft().menus().getFirst().items()).extracting(DraftItemResponse::name)
                .containsExactly("테스트전골양념", "테스트전골모듬햄");
        assertThat(statuses(reply)).containsExactly(ChatActionStatus.APPLIED);

        ChatReplyResponse again = chat(draftId, reply.draft().version(), "직접 끓일래", "[{\"type\": \"COOK_MYSELF\"}]");
        assertThat(again.draft()).isNull();
        assertThat(statuses(again)).containsExactly(ChatActionStatus.UNCHANGED);
    }

    @Test
    @DisplayName("대화: 완제품으로는 장바구니를 바꾸지 않는다 (안내만. 완제품은 [완제품 보기] 에서 직접 더 담는다)")
    void 대화_완제품으로는_바꾸지_않는다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        ChatReplyResponse reply = chat(draftId, 1L, "완제품으로 해줘", "[{\"type\": \"READY_MEAL\"}]");
        assertThat(reply.draft()).isNull();
        assertThat(reply.pendingChanges()).isEmpty();
        assertThat(statuses(reply)).containsExactly(ChatActionStatus.INFO);
        assertThat(draftService.get(userId, draftId).version()).isEqualTo(1L);
    }



    @Test
    @DisplayName("대화 결제: 바꾸지 않고 지갑 잔액·필요한 금액(상품 + 배송비)을 돌려준다")
    void 대화_결제_안내() {
        Long draftId = draftService.create(userId, List.of(MENU));
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 1000)", userId);
        int itemsAmount = draftService.getDraft(userId, draftId).menus().stream().flatMap(m -> m.items().stream())
                .mapToInt(i -> i.salePrice() * i.quantity()).sum();

        ChatReplyResponse reply = chat(draftId, 1L, "결제해줘", "[{\"type\": \"PAY\"}]");

        assertThat(reply.draft()).isNull();
        assertThat(reply.payment()).isEqualTo(ChatPaymentResponse.of(1000, itemsAmount, 3000));
        assertThat(reply.payment().shortfall()).isEqualTo(itemsAmount + 3000 - 1000);
    }

    @Test
    @DisplayName("대화: 처음 추천으로는 되돌리고, 다른 요리·해당 없는 말은 장바구니를 바꾸지 않는다")
    void 대화_되돌리기와_바꾸지_않는_말() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        ChatReplyResponse newMenu = chat(draftId, 2L, "김치찌개도 할래", "[{\"type\": \"NEW_MENU\", \"targets\": [\"김치찌개\"]}]");
        assertThat(newMenu.actions()).extracting(ChatActionResultResponse::type, ChatActionResultResponse::status, ChatActionResultResponse::targets)
                .containsExactly(tuple(ChatActionType.NEW_MENU, ChatActionStatus.INFO, List.of("김치찌개")));
        assertThat(newMenu.draft()).isNull();
        // 고를 동작이 없는 말: 도구를 주고 답하게 한다 (장바구니는 그대로). 답하기가 실패하면 answer 없이 (화면 안내 문장)
        given(llmClient.completeWithTools(eq("chat-answer"), anyString(), anyString(), anyInt(), anyString(), anyList()))
                .willReturn(new LlmReply("안녕하세요. 재료 빼기·넣기를 말로 할 수 있어요.", 0, 0));
        ChatReplyResponse other = chat(draftId, 2L, "안녕", "[]");
        assertThat(other.draft()).isNull();
        assertThat(other.actions()).isEmpty();
        assertThat(other.answer()).isEqualTo("안녕하세요. 재료 빼기·넣기를 말로 할 수 있어요.");
        given(llmClient.completeWithTools(eq("chat-answer"), anyString(), anyString(), anyInt(), anyString(), anyList()))
                .willThrow(new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE));
        assertThat(chat(draftId, 2L, "3인분으로 맞춰줘", "[{\"type\": \"UNSUPPORTED\"}]").answer()).isNull();

        ChatReplyResponse reset = chat(draftId, 2L, "처음으로 돌려줘", "[{\"type\": \"RESET\"}]");
        assertThat(reset.draft().menus().getFirst().items()).extracting(DraftItemResponse::name)
                .containsExactly("테스트전골양념", "테스트전골모듬햄");
    }

    @Test
    @DisplayName("대화: 재료 이름을 직접 말하면 바로 빼고·집에 있음으로 하고·다시 넣는다")
    void 대화_재료를_직접_말하면_바로_적용() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false)));

        ChatReplyResponse reply = chat(draftId, 2L, "테스트햄 빼고 테스트고추장은 집에 있어, 테스트라면사리도 넣어줘",
                "[{\"type\": \"EXCLUDE\", \"targets\": [\"테스트햄\"]}, {\"type\": \"HAVE\", \"targets\": [\"테스트고추장\"]}, "
                        + "{\"type\": \"INCLUDE\", \"targets\": [\"테스트라면사리\"]}]");

        assertThat(statuses(reply)).containsExactly(ChatActionStatus.APPLIED, ChatActionStatus.APPLIED, ChatActionStatus.APPLIED);
        assertThat(reply.pendingChanges()).isEmpty();
        MenuView menu = draftService.get(userId, draftId).menus().getFirst();
        assertThat(slot(menu, "테스트햄").state()).isEqualTo(SlotState.EXCLUDED);
        // 빼 달라고 한 햄이 든 모듬햄(햄·소시지)은 빠지고, 소시지는 소시지 상품으로 채운다
        assertThat(itemNames(menu)).doesNotContain("테스트전골모듬햄").anyMatch(name -> name.startsWith("테스트소시지"));
        assertThat(slot(menu, "테스트고추장").state()).isEqualTo(SlotState.HOME);
        assertThat(slot(menu, "테스트라면사리").state()).isEqualTo(SlotState.AUTO);
        assertThat(reply.draft().notices()).extracting(DraftNoticeResponse::type).contains(DraftNoticeType.AT_HOME);

        ChatReplyResponse again = chat(draftId, reply.draft().version(), "테스트햄 빼줘", "[{\"type\": \"EXCLUDE\", \"targets\": [\"테스트햄\"]}]");
        assertThat(statuses(again)).containsExactly(ChatActionStatus.UNCHANGED);
        assertThat(again.draft()).isNull();
    }

    @Test
    @DisplayName("대화: 넓은 말을 LLM 이 재료로 풀었으면 바꾸지 않고 묻는다 (확인 후 적용할 변경을 돌려준다)")
    void 대화_넓은_말은_묻는다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        ChatReplyResponse reply = chat(draftId, 1L, "매운 건 못 먹어",
                "[{\"type\": \"EXCLUDE\", \"targets\": [\"테스트고추장\", \"테스트고춧가루\"]}]");

        assertThat(reply.draft()).isNull();
        assertThat(statuses(reply)).containsExactly(ChatActionStatus.PROPOSED);
        assertThat(reply.pendingChanges()).extracting(DraftChangeRequest::type, DraftChangeRequest::state)
                .containsExactly(tuple(DraftChangeType.SET_SLOT_STATE, SlotState.EXCLUDED), tuple(DraftChangeType.SET_SLOT_STATE, SlotState.EXCLUDED));
        assertThat(draftService.get(userId, draftId).version()).isEqualTo(1L);
    }

    @Test
    @DisplayName("대화: 장바구니에 없는 재료는 못 찾았다고 하고, 알레르기는 23종으로 바꿔 바로 거른다 (없는 이름은 알린다)")
    void 대화_없는_재료와_알레르기() {
        Long draftId = draftService.create(userId, List.of(MENU));
        ChatReplyResponse reply = chat(draftId, 1L, "양파 빼줘, 그리고 나 우유랑 키위 알레르기 있어",
                "[{\"type\": \"EXCLUDE\", \"targets\": [\"양파\"]}, {\"type\": \"ALLERGY\", \"targets\": [\"우유\", \"키위\"]}]");

        assertThat(reply.actions()).extracting(ChatActionResultResponse::type, ChatActionResultResponse::status, ChatActionResultResponse::missing)
                .containsExactly(tuple(ChatActionType.EXCLUDE, ChatActionStatus.NOT_FOUND, List.of("양파")),
                        tuple(ChatActionType.ALLERGY, ChatActionStatus.APPLIED, List.of("키위")));
        assertThat(reply.draft().allergenIds()).containsExactly(MILK);
        assertThat(reply.draft().menus().getFirst().items()).extracting(DraftItemResponse::name).doesNotContain("테스트전골", "테스트소시지");
    }

    private void extraClue(String ingredient, boolean sold) {
        given(llmClient.complete(eq("extra-ingredient"), anyString(), org.mockito.ArgumentMatchers.contains(ingredient), anyInt(), anyString()))
                .willReturn(new LlmReply(sold
                        ? "{\"ingredients\": [{\"ingredient\": \"" + ingredient + "\", \"categoryIds\": [302], \"nameKeywords\": [\"" + ingredient
                        + "\"], \"criteria\": \"기준\"}]}"
                        : "{\"ingredients\": [{\"ingredient\": \"" + ingredient + "\", \"categoryIds\": [], \"nameKeywords\": []}]}", 0, 0));
    }

    @Test
    @DisplayName("대화: 요리의 재료 목록에 없는 재료를 넣어 달라고 하면 칸을 더해 상품을 담고, 상품이 없으면 못 찾았다고 한다")
    void 대화_목록에_없는_재료_추가() {
        product("테스트치즈A", 302L, "우유");
        extraClue("테스트치즈", true);
        extraClue("테스트송로버섯", false);
        Long draftId = draftService.create(userId, List.of(MENU));
        List<String> before = itemNames(draftService.get(userId, draftId).menus().getFirst());

        ChatReplyResponse added = chat(draftId, 1L, "테스트치즈 찾아줘", "[{\"type\": \"INCLUDE\", \"targets\": [\"테스트치즈\"]}]");

        assertThat(added.actions()).extracting(ChatActionResultResponse::type, ChatActionResultResponse::status, ChatActionResultResponse::targets)
                .containsExactly(tuple(ChatActionType.INCLUDE, ChatActionStatus.APPLIED, List.of("테스트치즈")));
        MenuView menu = draftService.get(userId, draftId).menus().getFirst();
        assertThat(slot(menu, "테스트치즈").state()).isEqualTo(SlotState.AUTO);
        assertThat(item(menu, "테스트치즈A").slotIds()).containsExactly(slot(menu, "테스트치즈").slotId());
        assertThat(itemNames(menu)).containsAll(before); // 담겨 있던 상품은 그대로

        // 이미 더한 재료를 또 말하면 칸을 다시 만들지 않는다
        ChatReplyResponse again = chat(draftId, added.draft().version(), "테스트치즈 넣어줘", "[{\"type\": \"INCLUDE\", \"targets\": [\"테스트치즈\"]}]");
        assertThat(statuses(again)).containsExactly(ChatActionStatus.UNCHANGED);

        // 우리 마트에 없는 재료: 칸은 생기고 빠진 재료로 남는다. 말하지 않은 재료 (LLM 이 지어낸 것) 는 더하지 않는다
        ChatReplyResponse none = chat(draftId, added.draft().version(), "테스트송로버섯도 넣어줘",
                "[{\"type\": \"INCLUDE\", \"targets\": [\"테스트송로버섯\", \"테스트캐비어\"]}]");
        assertThat(none.actions()).extracting(ChatActionResultResponse::status, ChatActionResultResponse::targets, ChatActionResultResponse::missing)
                .containsExactly(tuple(ChatActionStatus.NOT_FOUND, List.of(), List.of("테스트캐비어")),
                        tuple(ChatActionStatus.NO_PRODUCT, List.of("테스트송로버섯"), List.of()));
        MenuView after = draftService.get(userId, draftId).menus().getFirst();
        assertThat(after.uncoveredSlotIds()).contains(slot(after, "테스트송로버섯").slotId());
        assertThat(after.slots()).extracting(SlotView::ingredient).doesNotContain("테스트캐비어");
        assertThat(itemNames(after)).contains("테스트치즈A");
    }

    @Test
    @DisplayName("첫 요청의 조건: 넣어 달라고 한 재료가 요리의 재료 목록에 없으면 칸을 더해 담는다")
    void 첫_요청에서_목록에_없는_재료() {
        product("테스트치즈A", 302L, "우유");
        extraClue("테스트치즈", true);
        given(llmClient.complete(eq("request-interpretation"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"menus\": [\"테스트전골\"], \"allergies\": [], \"conditions\": \"테스트치즈가 들어갔으면 좋겠어\"}", 0, 0));
        given(llmClient.complete(eq("chat-action"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"actions\": [{\"type\": \"INCLUDE\", \"targets\": [\"테스트치즈\"]}]}", 0, 0));

        DraftResponse created = draftService.createDraft(userId, new DraftCreateRequest("테스트전골인데 테스트치즈가 들어갔으면 좋겠어")).draft();

        MenuView menu = draftService.get(userId, created.draftId()).menus().getFirst();
        assertThat(itemNames(menu)).contains("테스트치즈A");
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("첫 요청의 조건: 요리와 함께 말한 조건을 재료 목록이 나온 뒤 칸에 적용하고 안내한다")
    void 첫_요청_조건() {
        given(llmClient.complete(eq("request-interpretation"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"menus\": [\"테스트전골\"], \"allergies\": [], \"conditions\": \"테스트햄은 집에 있고 직접 끓일래\"}", 0, 0));
        given(llmClient.complete(eq("chat-action"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"actions\": [{\"type\": \"HAVE\", \"targets\": [\"테스트햄\"]}, {\"type\": \"COOK_MYSELF\"}, "
                        + "{\"type\": \"ALLERGY\", \"targets\": [\"우유\"]}]}", 0, 0));

        DraftResponse created = draftService.createDraft(userId, new DraftCreateRequest("테스트전골 할 건데 테스트햄은 집에 있고 직접 끓일래")).draft();

        MenuView menu = draftService.get(userId, created.draftId()).menus().getFirst();
        assertThat(slot(menu, "테스트햄").state()).isEqualTo(SlotState.HOME);
        assertThat(itemNames(menu)).doesNotContain("테스트전골");
        assertThat(created.allergenIds()).isEmpty(); // 조건의 알레르기는 쓰지 않는다 (알레르기는 해석이 따로 뽑는다)
        assertThat(created.notices()).extracting(DraftNoticeResponse::type, DraftNoticeResponse::text)
                .contains(tuple(DraftNoticeType.AT_HOME, "테스트햄은 집에 있다고 하셔서 담지 않았어요."));
    }

    @Test
    @DisplayName("완제품 더 담기: 재료는 그대로 두고 완제품만 는다. 겹치는 재료를 알리고, 빼도 재료는 그대로다. 완제품이 아니면 400")
    void 완제품_더_담기() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        Long readyMeal = productIds.get("테스트전골");

        DraftResponse added = draftService.updateDraft(userId, draftId, new DraftUpdateRequest(1L, List.of(
                new DraftChangeRequest(DraftChangeType.ADD_READY_MEAL, null, before.draftMenuId(), null, null, readyMeal, null, null, null, null))));

        DraftMenuResponse menu = added.menus().getFirst();
        assertThat(menu.items()).extracting(DraftItemResponse::name)
                .containsExactlyInAnyOrder("테스트전골양념", "테스트전골모듬햄", "테스트전골");
        DraftItemResponse item = menu.items().stream().filter(i -> i.productId().equals(readyMeal)).findFirst().orElseThrow();
        assertThat(item.kind()).isEqualTo(DraftItemKind.READY_MEAL);
        assertThat(item.slotIds()).isEmpty(); // 칸을 덮지 않는다
        assertThat(menu.ingredients()).extracting(DraftIngredientResponse::state)
                .containsExactlyElementsOf(before.slots().stream().map(SlotView::state).toList());
        assertThat(menu.readyMeals()).extracting(DraftReadyMealResponse::inDraft).containsExactly(true);
        assertThat(added.addedProductIds()).containsExactly(readyMeal);
        assertThat(added.notices()).extracting(DraftNoticeResponse::type, DraftNoticeResponse::text).contains(tuple(DraftNoticeType.CONTAINED,
                "테스트햄·테스트소시지·테스트고추장·테스트고춧가루는 완제품 테스트전골로 대신할 수 있어요. 겹치면 재료를 빼 주세요."));

        // 재료를 바꿔 다시 계산해도 완제품은 남고, 완제품을 빼도 재료는 그대로
        DraftResult home = draftService.apply(userId, draftId, 2L,
                List.of(DraftChange.setSlotState(slot(before, "테스트라면사리").slotId(), SlotState.HOME)));
        assertThat(itemNames(home.view().menus().getFirst())).contains("테스트전골");
        DraftResult removed = draftService.apply(userId, draftId, 3L, List.of(DraftChange.removeItem(readyMeal)));
        MenuView after = removed.view().menus().getFirst();
        assertThat(itemNames(after)).containsExactly("테스트전골양념", "테스트전골모듬햄");
        assertThat(slot(after, "테스트햄").state()).isEqualTo(SlotState.AUTO);

        assertThatThrownBy(() -> draftService.apply(userId, draftId, 4L,
                List.of(DraftChange.addReadyMeal(before.draftMenuId(), productIds.get("테스트전골양념")))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);
    }

    @Test
    @DisplayName("빈 칸 채우기에는 묶음을 쓰지 않고 그 재료의 상품만 쓴다. 처음 추천으로 되돌리면 고정이 풀리고 다시 묶음으로")
    void 빈_칸_채우기는_묶음_없이_되돌리기는_처음처럼() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        // 모듬햄을 소시지B 로 바꾸고 양념을 빼면 햄·고추장·고춧가루는 빠진 재료
        draftService.apply(userId, draftId, 1L,
                List.of(DraftChange.pin(slot(before, "테스트소시지").slotId(), productIds.get("테스트소시지B"))));
        draftService.apply(userId, draftId, 2L, List.of(DraftChange.removeItem(productIds.get("테스트전골양념"))));

        // 셋을 다시 담으면: 양념 묶음 1개가 상품 수는 더 적지만 쓰지 않고 재료마다 그 재료의 상품
        DraftResult back = draftService.apply(userId, draftId, 3L, List.of(
                DraftChange.setSlotState(slot(before, "테스트햄").slotId(), SlotState.AUTO),
                DraftChange.setSlotState(slot(before, "테스트고추장").slotId(), SlotState.AUTO),
                DraftChange.setSlotState(slot(before, "테스트고춧가루").slotId(), SlotState.AUTO)));
        assertThat(itemNames(back.view().menus().getFirst()))
                .containsExactlyInAnyOrder("테스트소시지B", "테스트고추장A", "테스트고춧가루A", "테스트햄A");

        DraftResult reset = draftService.apply(userId, draftId, 4L, List.of(DraftChange.resetMenu(before.draftMenuId())));
        MenuView menu = reset.view().menus().getFirst();
        assertThat(itemNames(menu)).containsExactly("테스트전골양념", "테스트전골모듬햄");
        assertThat(menu.items()).noneMatch(ItemView::pinned);
        assertThat(slot(menu, "테스트소시지").state()).isEqualTo(SlotState.AUTO);
        assertThat(slot(menu, "테스트라면사리").state()).isEqualTo(SlotState.OFF);
        assertThat(reset.removals()).extracting(DraftRemoval::reason).containsOnly(DraftRemovalReason.REBUILT);
    }

    @Test
    @DisplayName("알레르기가 바뀌면 고정한 상품도 거르고, 뺀 상품을 알려준다")
    void 알레르기가_바뀌면_고정한_상품도_거른다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        Long sausageSlot = slot(before, "테스트소시지").slotId();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.pin(sausageSlot, productIds.get("테스트소시지"))));

        DraftResult result = draftService.apply(userId, draftId, 2L, List.of(DraftChange.setAllergies(Set.of(MILK))));

        MenuView menu = result.view().menus().getFirst();
        assertThat(result.removedPinnedProductIds()).containsExactly(productIds.get("테스트소시지"));
        assertThat(result.removals()).extracting(DraftRemoval::productId, DraftRemoval::reason)
                .contains(tuple(productIds.get("테스트소시지"), DraftRemovalReason.ALLERGY));
        assertThat(slot(menu, "테스트소시지").state()).isEqualTo(SlotState.AUTO);
        assertThat(itemNames(menu)).doesNotContain("테스트소시지", "테스트전골");
        assertThat(result.view().allergenIds()).containsExactly(MILK);
        assertEverySlotCoveredOrUncovered(menu);
    }

    @Test
    @DisplayName("알레르기 표시가 없는 상품은 '알레르기 들어 있음' 이 아니라 '확인 필요' (UNCONFIRMED) 로 뺀다")
    void 표시_없는_상품은_확인_필요로_뺀다() {
        jdbc.update("UPDATE product SET allergy = NULL WHERE id = ?", productIds.get("테스트소시지B"));
        Long draftId = draftService.create(userId, List.of(MENU));
        Long sausageSlot = slot(draftService.get(userId, draftId).menus().getFirst(), "테스트소시지").slotId();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.pin(sausageSlot, productIds.get("테스트소시지B"))));

        DraftResult result = draftService.apply(userId, draftId, 2L, List.of(DraftChange.setAllergies(Set.of(MILK))));

        assertThat(result.removals()).extracting(DraftRemoval::productId, DraftRemoval::reason)
                .contains(tuple(productIds.get("테스트소시지B"), DraftRemovalReason.UNCONFIRMED));
        assertThat(result.removedPinnedProductIds()).contains(productIds.get("테스트소시지B"));
    }

    @Test
    @DisplayName("표시 없는 상품을 직접 확인하고 고르면 담기고, 알레르기를 바꾸면 다시 확인 필요로 빠진다")
    void 표시_없는_상품을_직접_확인하고_고른다() {
        Long unlabeled = productIds.get("테스트소시지B");
        jdbc.update("UPDATE product SET allergy = NULL WHERE id = ?", unlabeled);
        Long draftId = draftService.create(userId, List.of(MENU));
        Long sausageSlot = slot(draftService.get(userId, draftId).menus().getFirst(), "테스트소시지").slotId();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.setAllergies(Set.of(MILK))));

        assertThatThrownBy(() -> draftService.apply(userId, draftId, 2L, List.of(DraftChange.pin(sausageSlot, unlabeled))))
                .isInstanceOf(GeneralException.class);
        draftService.apply(userId, draftId, 2L, List.of(DraftChange.pinConfirmed(sausageSlot, unlabeled)));
        assertThat(draftService.getDraft(userId, draftId).menus().getFirst().items())
                .extracting(DraftItemResponse::productId).contains(unlabeled);

        DraftResult changed = draftService.apply(userId, draftId, 3L, List.of(DraftChange.setAllergies(Set.of(MILK, 3L))));
        assertThat(changed.removals()).extracting(DraftRemoval::productId, DraftRemoval::reason)
                .contains(tuple(unlabeled, DraftRemovalReason.UNCONFIRMED));
    }

    @Test
    @DisplayName("완제품 목록: 알레르기로 못 쓰는 완제품과 빼 달라고 한 재료가 든 완제품은 없다. 그런 완제품은 더 담을 수도 없다")
    void 완제품_목록에서_빠지는_것() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();

        DraftResponse allergy = draftService.updateDraft(userId, draftId, 1L, List.of(DraftChange.setAllergies(Set.of(MILK))));
        assertThat(allergy.menus().getFirst().readyMeals()).isEmpty();
        assertThat(allergy.notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.READY_MEAL_ABSENT);
        assertThatThrownBy(() -> draftService.apply(userId, draftId, 2L,
                List.of(DraftChange.addReadyMeal(before.draftMenuId(), productIds.get("테스트전골")))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);

        DraftResponse noAllergy = draftService.updateDraft(userId, draftId, 2L, List.of(DraftChange.setAllergies(Set.of())));
        assertThat(noAllergy.menus().getFirst().readyMeals()).hasSize(1);

        DraftResponse excluded = draftService.updateDraft(userId, draftId, 3L,
                List.of(DraftChange.setSlotState(slot(before, "테스트햄").slotId(), SlotState.EXCLUDED)));
        assertThat(excluded.menus().getFirst().readyMeals()).isEmpty();
    }

    @Test
    @DisplayName("그 칸의 후보가 아닌 상품, 알레르기가 든 상품은 고정할 수 없다")
    void 고정할_수_없는_상품() {
        jdbc.update("INSERT INTO user_allergen (user_id, allergen_id) VALUES (?, ?)", userId, MILK);
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();

        assertThatThrownBy(() -> draftService.apply(userId, draftId, 1L,
                List.of(DraftChange.pin(slot(before, "테스트햄").slotId(), productIds.get("테스트고추장A")))))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        assertThatThrownBy(() -> draftService.apply(userId, draftId, 1L,
                List.of(DraftChange.pin(slot(before, "테스트소시지").slotId(), productIds.get("테스트소시지")))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);
    }

    @Test
    @DisplayName("버전이 다르면 충돌이고 아무것도 바뀌지 않는다")
    void 버전_충돌() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();

        assertThatThrownBy(() -> draftService.apply(userId, draftId, 0L,
                List.of(DraftChange.setReadyMealAllowed(before.draftMenuId(), false))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        DraftView after = draftService.get(userId, draftId);
        assertThat(after.version()).isEqualTo(1L);
        assertThat(after.menus().getFirst().readyMealAllowed()).isTrue();
    }

    @Test
    @DisplayName("다른 사람의 초안은 읽거나 바꿀 수 없다")
    void 다른_사람의_초안() {
        Long draftId = draftService.create(userId, List.of(MENU));

        assertThatThrownBy(() -> draftService.get(otherUserId, draftId))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
        assertThatThrownBy(() -> draftService.apply(otherUserId, draftId, 1L, List.of()))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
    }

    @Test
    @DisplayName("응답: 재료 목록에 구분·기준, 담긴 상품에 가격·판정, 묶음으로 담았다는 안내. 준비가 끝난 초안이다")
    void 응답에_재료_근거와_안내가_있다() {
        DraftResponse response = draftService.getDraft(userId, draftService.create(userId, List.of(MENU)));

        assertThat(response.status()).isEqualTo(DraftStatus.DRAFTING);
        DraftMenuResponse menu = response.menus().getFirst();
        assertThat(menu.ingredients()).extracting(DraftIngredientResponse::ingredient, DraftIngredientResponse::type,
                        DraftIngredientResponse::criteria)
                .contains(tuple("테스트햄", IngredientType.REQUIRED, "테스트햄 기준"),
                        tuple("테스트라면사리", IngredientType.PREFERENCE, "테스트라면사리 기준"));
        DraftItemResponse item = menu.items().getFirst();
        assertThat(item.name()).isEqualTo("테스트전골양념");
        assertThat(item.price()).isEqualTo(3000);
        assertThat(item.grade()).isEqualTo(DraftItemGrade.MATCH);
        assertThat(response.notices()).extracting(DraftNoticeResponse::type, DraftNoticeResponse::text)
                .containsExactly(tuple(DraftNoticeType.PARTIAL, "테스트고추장·테스트고춧가루는 테스트전골양념 하나로 담았어요."),
                        tuple(DraftNoticeType.PARTIAL, "테스트햄·테스트소시지는 테스트전골모듬햄 하나로 담았어요."),
                        tuple(DraftNoticeType.PREFERENCE_OFF, "테스트라면사리는 취향 재료라 담지 않았어요. 넣고 싶은 걸 골라 주세요."));
    }

    @Test
    @DisplayName("응답: 맞는 상품이 없어 애매한 묶음을 담으면 원래요리와 함께 비슷한 요리로 담았다고 알린다")
    void 애매한_상품은_원래요리와_함께_알린다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS', original_dish = '테스트볶음' WHERE menu_key = ?", MENU);

        DraftResponse response = draftService.getDraft(userId, draftService.create(userId, List.of(MENU)));

        DraftItemResponse item = response.menus().getFirst().items().getFirst();
        assertThat(item.grade()).isEqualTo(DraftItemGrade.AMBIGUOUS);
        assertThat(item.originalDish()).isEqualTo("테스트볶음");
        assertThat(response.notices()).extracting(DraftNoticeResponse::text)
                .contains("테스트전골과 맞는 상품이 없어 비슷한 요리로 담았어요: 테스트전골양념 (테스트볶음)");
    }

    @Test
    @DisplayName("변경 응답: 양념·모듬햄을 묶음으로 알리고, 모듬햄에 들어 있는 고추장은 빼도 된다고 알린다")
    void 직접_요리로_바꾸면_묶음과_들어_있음을_알린다() {
        jdbc.update("DELETE FROM ai_substitute WHERE menu_key = ?", MENU);
        store.saveSubstitutes(MENU, Map.of(
                productIds.get("테스트전골"), Substitute.of(SubstituteKind.READY_MEAL, ids("테스트햄", "테스트소시지", "테스트고추장", "테스트고춧가루")),
                productIds.get("테스트전골양념"), Substitute.of(SubstituteKind.PARTIAL, ids("테스트고추장", "테스트고춧가루")),
                productIds.get("테스트전골모듬햄"), Substitute.of(SubstituteKind.PARTIAL, ids("테스트햄", "테스트소시지"), ids("테스트고추장"))),
                SubstitutePrompt.VERSION, "test-model");
        Long draftId = draftService.create(userId, List.of(MENU));
        Long menuId = draftService.get(userId, draftId).menus().getFirst().draftMenuId();

        DraftResponse response = draftService.updateDraft(userId, draftId, new DraftUpdateRequest(1L, List.of(
                new DraftChangeRequest(DraftChangeType.SET_READY_MEAL_ALLOWED, null, menuId, null, false, null, null, null, null, null))));

        assertThat(response.version()).isEqualTo(2L);
        DraftItemResponse ham = response.menus().getFirst().items().stream().filter(i -> i.name().equals("테스트전골모듬햄")).findFirst()
                .orElseThrow();
        assertThat(ham.containedSlotIds()).hasSize(1);
        assertThat(response.notices()).extracting(DraftNoticeResponse::type, DraftNoticeResponse::text).containsExactly(
                tuple(DraftNoticeType.PARTIAL, "테스트고추장·테스트고춧가루는 테스트전골양념 하나로 담았어요."),
                tuple(DraftNoticeType.PARTIAL, "테스트햄·테스트소시지는 테스트전골모듬햄 하나로 담았어요."),
                tuple(DraftNoticeType.CONTAINED, "테스트고추장은 테스트전골모듬햄에 들어 있어서 빼도 돼요."),
                tuple(DraftNoticeType.PREFERENCE_OFF, "테스트라면사리는 취향 재료라 담지 않았어요. 넣고 싶은 걸 골라 주세요."));
    }

    @Test
    @DisplayName("취향 재료를 담으면 그 재료는 취향 안내에서 빠지고, 담긴 상품에 들어 있는 취향 재료도 안내하지 않는다")
    void 취향_재료_안내() {
        Long draftId = draftService.create(userId, List.of(MENU));
        DraftView view = draftService.get(userId, draftId);
        Long ramen = slot(view.menus().getFirst(), "테스트라면사리").slotId();
        product("테스트라면사리A", 402L, "밀");

        DraftResponse response = draftService.updateDraft(userId, draftId, new DraftUpdateRequest(1L, List.of(
                new DraftChangeRequest(DraftChangeType.SET_SLOT_STATE, ramen, null, SlotState.AUTO, null, null, null, null, null, null))));

        assertThat(response.notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.PREFERENCE_OFF);

        // 담긴 모듬햄에 라면사리가 들어 있다고 판정이 바뀐 경우
        jdbc.update("DELETE FROM ai_substitute WHERE menu_key = ? AND product_id = ?", MENU, productIds.get("테스트전골모듬햄"));
        store.saveSubstitutes(MENU, Map.of(productIds.get("테스트전골모듬햄"),
                Substitute.of(SubstituteKind.PARTIAL, ids("테스트햄", "테스트소시지"), ids("테스트라면사리"))),
                SubstitutePrompt.VERSION, "test-model");
        DraftResponse off = draftService.updateDraft(userId, draftId, new DraftUpdateRequest(2L, List.of(
                new DraftChangeRequest(DraftChangeType.SET_SLOT_STATE, ramen, null, SlotState.OFF, null, null, null, null, null, null))));

        assertThat(off.notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.PREFERENCE_OFF);
    }

    @Test
    @DisplayName("변경 요청에 그 종류에 필요한 칸이 없으면 400")
    void 변경에_필요한_칸이_없으면_400() {
        Long draftId = draftService.create(userId, List.of(MENU));

        assertThatThrownBy(() -> draftService.updateDraft(userId, draftId, new DraftUpdateRequest(1L, List.of(
                new DraftChangeRequest(DraftChangeType.PIN, 1L, null, null, null, null, null, null, null, null)))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);
    }

    @Test
    @DisplayName("초안 담기: 상품이 장바구니에 담기고 (그 요리 묶음으로) 초안은 담음이 된다. 같은 버전으로 두 번 누르면 409")
    void 초안_담기() {
        Long draftId = draftService.create(userId, List.of(MENU));

        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L));

        Long draftMenuId = jdbc.queryForObject("SELECT id FROM ai_cart_draft_menu WHERE draft_id = ?", Long.class, draftId);
        assertThat(cart.items()).extracting(CartItemResponse::productName, CartItemResponse::quantity, CartItemResponse::aiCartMenus)
                .containsExactlyInAnyOrder(tuple("테스트전골양념", 1, List.of(new CartItemAiMenuResponse(draftMenuId, MENU))),
                        tuple("테스트전골모듬햄", 1, List.of(new CartItemAiMenuResponse(draftMenuId, MENU))));
        assertThat(jdbc.queryForObject("SELECT status FROM ai_cart_draft WHERE id = ?", String.class, draftId)).isEqualTo("COMMITTED");
        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(1L)))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        assertThat(draftService.get(userId, draftId).status()).isEqualTo(DraftStatus.COMMITTED); // 담은 뒤에도 볼 수 있다
    }

    @Test
    @DisplayName("담은 뒤 고치고 다시 담기: 고치면 작성 중으로 돌아간다. 더 담기(ADD)는 전에 담은 상품을 두고, 바꾸기(REPLACE)는 같은 요리로 담아 둔 상품을 뺀다")
    void 담은_뒤_고치고_다시_담기() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        commitService.commit(userId, draftId, new DraftCommitRequest(1L)); // 양념 + 모듬햄

        draftService.apply(userId, draftId, 2L, // 모듬햄을 소시지B 로: 양념 + 소시지B
                List.of(DraftChange.pin(slot(before, "테스트소시지").slotId(), productIds.get("테스트소시지B"))));
        assertThat(jdbc.queryForObject("SELECT status FROM ai_cart_draft WHERE id = ?", String.class, draftId)).isEqualTo("DRAFTING");

        CartResponse added = commitService.commit(userId, draftId, new DraftCommitRequest(3L, DraftCommitMode.ADD));
        assertThat(added.items()).extracting(CartItemResponse::productName)
                .containsExactlyInAnyOrder("테스트전골양념", "테스트전골모듬햄", "테스트소시지B");

        CartResponse replaced = commitService.commit(userId, draftId, new DraftCommitRequest(4L, DraftCommitMode.REPLACE));
        assertThat(replaced.items()).extracting(CartItemResponse::productName)
                .containsExactlyInAnyOrder("테스트전골양념", "테스트소시지B");
    }

    @Test
    @DisplayName("바꾸기(REPLACE)는 다른 초안이 같은 요리로 담은 상품도 빼고, 직접 담은 상품은 그대로 둔다")
    void 바꾸기는_같은_요리만_뺀다() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get("테스트햄A")); // 직접 담음
        Long first = draftService.create(userId, List.of(MENU));
        commitService.commit(userId, first, new DraftCommitRequest(1L)); // 양념 + 모듬햄

        Long second = draftService.create(userId, List.of(MENU));
        Long sausageSlot = slot(draftService.get(userId, second).menus().getFirst(), "테스트소시지").slotId();
        draftService.apply(userId, second, 1L, List.of(DraftChange.pin(sausageSlot, productIds.get("테스트소시지B")))); // 양념 + 소시지B
        CartResponse cart = commitService.commit(userId, second, new DraftCommitRequest(2L, DraftCommitMode.REPLACE));

        assertThat(cart.items()).extracting(CartItemResponse::productName)
                .containsExactlyInAnyOrder("테스트햄A", "테스트전골양념", "테스트소시지B");
    }

    @Test
    @DisplayName("초안 담기: 장바구니에 이미 있으면 묻지 않고 그 상품까지 요리 묶음으로 옮긴다. 수량은 더하지 않고 모자랄 때만 채운다")
    void 장바구니에_이미_있으면_포함한다() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 2)", userId, productIds.get("테스트전골양념"));
        Long draftId = draftService.create(userId, List.of(MENU));

        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L));

        CartItemResponse existing = cart.items().stream().filter(i -> i.productName().equals("테스트전골양념")).findFirst().orElseThrow();
        assertThat(existing.quantity()).isEqualTo(2);
        assertThat(existing.aiCartMenus()).extracting(CartItemAiMenuResponse::menuName).containsExactly(MENU);
    }

    @Test
    @DisplayName("초안 담기: 다른 요리가 담은 상품을 또 담으면 수량은 그대로, 요리만 더해진다 (장바구니의 공통 묶음)")
    void 두_요리가_같이_쓰는_상품() {
        Long first = draftService.create(userId, List.of(MENU));
        commitService.commit(userId, first, new DraftCommitRequest(1L));
        Long second = draftService.create(userId, List.of(MENU));

        CartResponse cart = commitService.commit(userId, second, new DraftCommitRequest(1L));

        assertThat(cart.items()).hasSize(2).extracting(CartItemResponse::quantity).containsOnly(1);
        assertThat(cart.items()).allSatisfy(i -> assertThat(i.aiCartMenus()).hasSize(2));
    }

    @Test
    @DisplayName("초안 담기: 장바구니 수량이 초안보다 적으면 초안 수량으로 올린다. 본 버전이 아니면 409")
    void 모자라면_채우고_버전() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView menu = draftService.get(userId, draftId).menus().getFirst();
        jdbc.update("UPDATE ai_cart_draft_item SET quantity = 3 WHERE draft_menu_id = ?", menu.draftMenuId());
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get("테스트전골양념"));

        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(0L)))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L));

        assertThat(cart.items()).extracting(CartItemResponse::quantity).containsOnly(3);
    }

    @Test
    @DisplayName("결제까지: 초안 → 담기 → 주문서 → 잔액 결제. 주문은 결제됨, 재고는 줄고, 장바구니는 비고, 잔액은 결제액만큼 준다")
    void 결제까지() {
        Long draftId = draftService.create(userId, List.of(MENU));
        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L));
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 100000)", userId);
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', 100000, 100000, 'WALLET_CHARGE', ?)", userId, userId);
        int stockBefore = jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productIds.get("테스트전골양념"));

        OrderResponse order = orderService.create(userId, new OrderCreateRequest(cart.items().stream()
                .map(i -> new OrderItemRequest(i.productId(), i.quantity())).toList()));
        PaymentResponse payment = paymentService.pay(userId, order.orderId(), new PaymentRequest(PaymentMethod.WALLET,
                cart.items().stream().map(CartItemResponse::cartItemId).toList()));

        assertThat(orderService.getOrder(userId, order.orderId()).status()).isEqualTo(OrderStatus.PAID);
        assertThat(payment.balanceAfter()).isEqualTo(100000 - order.totalAmount());
        assertThat(jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productIds.get("테스트전골양념")))
                .isEqualTo(stockBefore - 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id = ?", Integer.class, userId)).isZero();
    }

    @Test
    @DisplayName("결제한 초안: 조회·내역에 결제 주문이 보이고, 바꾸기·담기는 409. 복제본은 같은 상품으로 시작하고 결제 전이라 바꿀 수 있다")
    void 결제한_초안과_복제() {
        Long draftId = draftService.create(userId, List.of(MENU));
        DraftResponse before = draftService.getDraft(userId, draftId);
        assertThat(before.paidOrderId()).isNull();
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 100000)", userId);
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', 100000, 100000, 'WALLET_CHARGE', ?)", userId, userId);
        List<OrderItemRequest> items = before.menus().stream().flatMap(m -> m.items().stream())
                .map(i -> new OrderItemRequest(i.productId(), i.quantity())).toList();

        // 주문서만 만든 것은 결제가 아니다
        OrderResponse order = orderService.create(userId, new OrderCreateRequest(items, draftId));
        assertThat(draftService.getDraft(userId, draftId).paidOrderId()).isNull();
        paymentService.pay(userId, order.orderId(), new PaymentRequest(PaymentMethod.WALLET, null));

        assertThat(draftService.getDraft(userId, draftId).paidOrderId()).isEqualTo(order.orderId());
        assertThat(historyService.getHistory(userId, new DraftHistoryRequest(null, 10)).content())
                .filteredOn(h -> h.draftId().equals(draftId)).extracting(DraftHistoryResponse::paidOrderId).containsExactly(order.orderId());
        assertThatThrownBy(() -> draftService.apply(userId, draftId, before.version(), List.of()))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_PAID);
        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(before.version())))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_PAID);

        DraftResponse copy = copyService.copy(userId, draftId);

        assertThat(copy.draftId()).isNotEqualTo(draftId);
        assertThat(copy.status()).isEqualTo(DraftStatus.DRAFTING);
        assertThat(copy.paidOrderId()).isNull();
        assertThat(copy.menus().stream().flatMap(m -> m.items().stream()).map(i -> i.productId() + "x" + i.quantity()).toList())
                .containsExactlyElementsOf(before.menus().stream().flatMap(m -> m.items().stream())
                        .map(i -> i.productId() + "x" + i.quantity()).toList());
        assertThat(copy.menus().stream().flatMap(m -> m.ingredients().stream()).count())
                .isEqualTo(before.menus().stream().flatMap(m -> m.ingredients().stream()).count());
        // 복제본은 바꿀 수 있다 (변경 없이 다시 계산)
        draftService.apply(userId, copy.draftId(), copy.version(), List.of());
        // 남의 초안 id 는 주문에 남지 않는다
        Long otherOrder = orderService.create(userId, new OrderCreateRequest(items, Long.MAX_VALUE)).orderId();
        assertThat(jdbc.queryForObject("SELECT ai_cart_draft_id FROM orders WHERE id = ?", Long.class, otherOrder)).isNull();
    }

    @Test
    @DisplayName("열량 낮게: 같은 등급 후보 중 100g당 열량이 낮은 상품을 고른다. 끄면 원래 추천으로. 열량이 없는 상품과는 견주지 않는다")
    void 열량_낮게() {
        product("테스트고추장B", 502L, "대두");
        nutrient("테스트고추장A", "1회 제공량 20g 열량 60kcal");   // 100g당 300
        nutrient("테스트고추장B", "100g당 180kcal");
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        // 고춧가루를 빼면 양념 묶음을 못 써서 고추장은 낱개로 담긴다
        DraftResponse normal = draftService.updateDraft(userId, draftId, 1L,
                List.of(DraftChange.setSlotState(slot(before, "테스트고춧가루").slotId(), SlotState.EXCLUDED)));
        assertThat(normal.lowCalorie()).isFalse();
        assertThat(normal.menus().getFirst().items()).extracting(DraftItemResponse::name).contains("테스트고추장A").doesNotContain("테스트고추장B");

        DraftResponse low = draftService.updateDraft(userId, draftId, 2L, List.of(DraftChange.setLowCalorie(true)));

        assertThat(low.lowCalorie()).isTrue();
        assertThat(low.menus().getFirst().items()).extracting(DraftItemResponse::name, DraftItemResponse::kcalPer100)
                .contains(tuple("테스트고추장B", 180)).doesNotContain(tuple("테스트고추장A", 300));
        assertThat(low.menus().getFirst().items()).extracting(DraftItemResponse::name).contains("테스트전골모듬햄"); // 열량 없는 상품은 그대로
        assertThat(low.notices()).filteredOn(n -> n.type() == DraftNoticeType.LOW_CALORIE).extracting(DraftNoticeResponse::text)
                .containsExactly("테스트고추장은 100g당 300kcal 상품 대신 180kcal 상품으로 골랐어요.");
        assertThat(slot(draftService.get(userId, draftId).menus().getFirst(), "테스트고춧가루").state()).isEqualTo(SlotState.EXCLUDED);

        ChatReplyResponse reply = chat(draftId, 3L, "칼로리는 상관없어", "[{\"type\": \"NORMAL_CALORIE\"}]");

        assertThat(reply.draft().lowCalorie()).isFalse();
        assertThat(reply.draft().menus().getFirst().items()).extracting(DraftItemResponse::name).contains("테스트고추장A");
        assertThat(reply.draft().notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.LOW_CALORIE);
    }

    @Test
    @DisplayName("건강 정보에 다이어트 중을 켜 두면 새 초안이 열량 낮게로 시작한다. 첫 요청에서 말해도 켜진다")
    void 열량_낮게로_시작() {
        assertThat(draftService.getDraft(userId, draftService.create(userId, List.of(MENU))).lowCalorie()).isFalse();
        given(llmClient.complete(eq("request-interpretation"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"menus\": [\"테스트전골\"], \"allergies\": [], \"conditions\": \"다이어트 중인데\"}", 0, 0));
        given(llmClient.complete(eq("chat-action"), anyString(), anyString(), anyInt(), anyString()))
                .willReturn(new LlmReply("{\"actions\": [{\"type\": \"LOW_CALORIE\"}]}", 0, 0));
        assertThat(draftService.createDraft(userId, new DraftCreateRequest("다이어트 중인데 테스트전골")).draft().lowCalorie()).isTrue();

        userDietService.update(userId, new UserDietUpdateRequest(true));

        assertThat(userDietService.get(userId).lowCalorie()).isTrue();
        assertThat(draftService.getDraft(userId, draftService.create(userId, List.of(MENU))).lowCalorie()).isTrue();
    }

    @Test
    @DisplayName("내역에서 지우기: 지운 초안은 내역·조회에 없고 (404), 장바구니에 담은 상품은 남는다. 남의 초안·두 번 지우기는 404")
    void 내역에서_지우기() {
        Long draftId = draftService.create(userId, List.of(MENU));
        commitService.commit(userId, draftId, new DraftCommitRequest(1L));

        assertThatThrownBy(() -> historyService.delete(otherUserId, draftId))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
        historyService.delete(userId, draftId);

        assertThatThrownBy(() -> draftService.get(userId, draftId))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
        assertThatThrownBy(() -> historyService.delete(userId, draftId))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id = ?", Integer.class, userId)).isEqualTo(2);
    }

    /** 불변조건 3: 덮을 칸(자동·직접)은 상품으로 덮이거나 "없음" 이다 */
    private static void assertEverySlotCoveredOrUncovered(MenuView menu) {
        Set<Long> covered = new HashSet<>();
        menu.items().forEach(i -> covered.addAll(i.slotIds()));
        for (SlotView slot : menu.slots()) {
            if (slot.state().toCover() || slot.state() == SlotState.PINNED) {
                assertThat(covered.contains(slot.slotId()) || menu.uncoveredSlotIds().contains(slot.slotId()))
                        .as(slot.ingredient()).isTrue();
            }
        }
    }

    private static List<String> itemNames(MenuView menu) {
        return menu.items().stream().map(ItemView::name).toList();
    }

    private static ItemView item(MenuView menu, String name) {
        return menu.items().stream().filter(i -> i.name().equals(name)).findFirst().orElseThrow();
    }

    private static SlotView slot(MenuView menu, String ingredient) {
        return menu.slots().stream().filter(s -> s.ingredient().equals(ingredient)).findFirst().orElseThrow();
    }

    private List<Long> ids(String... names) {
        return java.util.Arrays.stream(names).map(ingredientIds::get).toList();
    }

    @Test
    @DisplayName("장바구니 검사: 내 알레르기가 표시에 있으면 PRESENT (근거 포함), 표시가 있고 안 걸리면 ABSENT, 표시가 없으면 UNCONFIRMED")
    void 장바구니_알레르기_검사() {
        jdbc.update("INSERT INTO user_allergen (user_id, allergen_id) VALUES (?, ?)", userId, MILK);
        jdbc.update("UPDATE product SET allergy = NULL WHERE id = ?", productIds.get("테스트고춧가루A"));
        for (String name : List.of("테스트전골", "테스트햄A", "테스트고춧가루A")) {
            jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get(name));
        }

        CartAllergyCheckResponse result = cartAllergyCheckService.check(userId, null, null);

        assertThat(result.allergens()).containsExactly("우유");
        assertThat(result.items()).extracting(CartAllergyItemResponse::productName, CartAllergyItemResponse::verdict).containsExactly(
                tuple("테스트고춧가루A", AllergyVerdict.UNCONFIRMED), tuple("테스트햄A", AllergyVerdict.ABSENT),
                tuple("테스트전골", AllergyVerdict.PRESENT));
        assertThat(result.items().getLast().matches()).extracting(CartAllergyMatchResponse::allergen, CartAllergyMatchResponse::source)
                .containsExactly(tuple("우유", AllergenSource.LABEL));
    }

    @Test
    @DisplayName("장바구니 검사: 고른 상품만 검사한다. 남의 장바구니 id 는 무시")
    void 고른_상품만_검사() {
        jdbc.update("INSERT INTO user_allergen (user_id, allergen_id) VALUES (?, ?)", userId, MILK);
        for (String name : List.of("테스트전골", "테스트햄A")) {
            jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get(name));
        }
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", otherUserId, productIds.get("테스트전골"));
        Long mine = jdbc.queryForObject("SELECT id FROM cart_item WHERE user_id = ? AND product_id = ?", Long.class,
                userId, productIds.get("테스트전골"));
        Long others = jdbc.queryForObject("SELECT id FROM cart_item WHERE user_id = ?", Long.class, otherUserId);

        CartAllergyCheckResponse result = cartAllergyCheckService.check(userId, List.of(mine, others), null);

        assertThat(result.items()).extracting(CartAllergyItemResponse::cartItemId, CartAllergyItemResponse::verdict)
                .containsExactly(tuple(mine, AllergyVerdict.PRESENT));
    }

    @Test
    @DisplayName("장바구니 검사: 알레르기를 골라 보내면 내 정보 대신 그 알레르기로 검사하고 저장하지 않는다")
    void 고른_알레르기로_검사() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get("테스트전골"));

        CartAllergyCheckResponse result = cartAllergyCheckService.check(userId, null, List.of(MILK));

        assertThat(result.allergens()).containsExactly("우유");
        assertThat(result.items()).extracting(CartAllergyItemResponse::verdict).containsExactly(AllergyVerdict.PRESENT);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM user_allergen WHERE user_id = ?", Integer.class, userId)).isZero();
    }

    @Test
    @DisplayName("장바구니 검사: 저장한 알레르기가 없으면 기준이 비고 모두 ABSENT")
    void 알레르기_없이_검사() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 1)", userId, productIds.get("테스트전골"));

        CartAllergyCheckResponse result = cartAllergyCheckService.check(userId, null, null);

        assertThat(result.allergens()).isEmpty();
        assertThat(result.items()).extracting(CartAllergyItemResponse::verdict).containsExactly(AllergyVerdict.ABSENT);
    }

    @Test
    @DisplayName("내역: 최신순, 요청 문장·메뉴·상품 수·금액, 커서로 다음 페이지. 남의 초안은 없다")
    void 장보기_내역() {
        Long first = draftService.create(userId, List.of(MENU));
        draftStore.saveRequestMessage(first, " 테스트전골 해줘 ");
        Long second = draftService.create(userId, List.of(MENU));
        draftService.create(otherUserId, List.of(MENU));

        CursorResponse<DraftHistoryResponse> page1 = historyService.getHistory(userId, new DraftHistoryRequest(null, 1));
        CursorResponse<DraftHistoryResponse> page2 = historyService.getHistory(userId, new DraftHistoryRequest(page1.nextCursor(), 1));

        assertThat(page1.content()).extracting(DraftHistoryResponse::draftId).containsExactly(second);
        assertThat(page1.hasNext()).isTrue();
        DraftHistoryResponse older = page2.content().getFirst();
        assertThat(older.draftId()).isEqualTo(first);
        assertThat(older.message()).isEqualTo("테스트전골 해줘");
        assertThat(older.menuNames()).containsExactly(MENU);
        assertThat(older.itemCount()).isPositive();
        assertThat(older.amount()).isEqualTo(3000L * older.itemCount());
        assertThat(page2.hasNext()).isFalse();
    }

    private Long user(String providerId) {
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, '테스트')", providerId);
        return jdbc.queryForObject("SELECT id FROM users WHERE provider = 'DUMMY' AND provider_id = ?", Long.class, providerId);
    }

    private void nutrient(String productName, String nutrient) {
        jdbc.update("UPDATE product SET nutrient = ? WHERE id = ?", nutrient, productIds.get(productName));
    }

    private void product(String name, long categoryId, String allergy) {
        String reportNo = REPORT_PREFIX + (productIds.size() + 1);
        jdbc.update("INSERT INTO product (report_no, name, category_id, allergy, raw_materials, price) VALUES (?, ?, ?, ?, ?, ?)",
                reportNo, name, categoryId, allergy, "정제수", 3000);
        Long id = jdbc.queryForObject("SELECT id FROM product WHERE report_no = ?", Long.class, reportNo);
        jdbc.update("INSERT INTO stock (product_id, quantity) VALUES (?, ?)", id, 10);
        productIds.put(name, id);
    }

    private static MenuIngredientDraft draft(String name, long categoryId, boolean optional) {
        return new MenuIngredientDraft(name, List.of(categoryId), List.of(name), List.of(), List.of(), name + " 기준", optional, false);
    }
}
