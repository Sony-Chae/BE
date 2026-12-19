package com.sonchae.aicart.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonchae.aicart.constants.DraftChangeType;
import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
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
import com.sonchae.aicart.domain.DraftResult;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.aicart.domain.DraftView.ItemView;
import com.sonchae.aicart.domain.DraftView.MenuView;
import com.sonchae.aicart.domain.DraftView.SlotView;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.FitJudgementPrompt;
import com.sonchae.aicart.llm.MenuFitPrompt;
import com.sonchae.aicart.llm.MenuIngredientDraft;
import com.sonchae.aicart.llm.MenuIngredientPrompt;
import com.sonchae.aicart.llm.SubstitutePrompt;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.aicart.constants.CartMergePolicy;
import com.sonchae.aicart.controller.dto.request.DraftCommitRequest;
import com.sonchae.aicart.controller.dto.response.CartConflictItem;
import com.sonchae.aicart.exception.DraftCartConflictException;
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
    @MockitoBean AiCartLlmClient llmClient;
    @MockitoBean FitJudgementService fitJudgementService;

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
        jdbc.update("DELETE FROM order_payment WHERE order_id IN (SELECT id FROM orders WHERE user_id IN " + users + ")");
        jdbc.update("DELETE FROM order_item WHERE order_id IN (SELECT id FROM orders WHERE user_id IN " + users + ")");
        jdbc.update("DELETE FROM orders WHERE user_id IN " + users);
        jdbc.update("DELETE FROM wallet_ledger WHERE user_id IN " + users);
        jdbc.update("DELETE FROM wallet WHERE user_id IN " + users);
        jdbc.update("DELETE d FROM ai_cart_draft d JOIN users u ON u.id = d.user_id WHERE u.provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE a FROM user_allergen a JOIN users u ON u.id = a.user_id WHERE u.provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE FROM users WHERE provider_id LIKE ?", PROVIDER_ID + "%");
        jdbc.update("DELETE f FROM ai_fit_judgement f JOIN ai_menu_ingredient i ON i.id = f.menu_ingredient_id WHERE i.menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_substitute WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu_fit WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu WHERE menu_key = ?", MENU);
        jdbc.update("DELETE FROM ai_menu_ingredient WHERE menu_key = ?", MENU);
        jdbc.update("DELETE s FROM stock s JOIN product p ON p.id = s.product_id WHERE p.report_no LIKE ?", REPORT_PREFIX + "%");
        jdbc.update("DELETE FROM product WHERE report_no LIKE ?", REPORT_PREFIX + "%");
    }

    @Test
    @DisplayName("만들면 완제품 하나를 담고, 취향 재료는 안 담음으로 시작한다")
    void 만들면_완제품_하나() {
        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        MenuView menu = view.menus().getFirst();
        assertThat(view.version()).isEqualTo(1L);
        assertThat(itemNames(menu)).containsExactly("테스트전골");
        assertThat(menu.items().getFirst().kind()).isEqualTo(DraftItemKind.READY_MEAL);
        assertThat(slot(menu, "테스트라면사리").state()).isEqualTo(SlotState.OFF);
        assertEverySlotCoveredOrUncovered(menu);
        verify(llmClient, never()).complete(anyString(), anyString(), anyString(), anyInt());
        verify(fitJudgementService, never()).judge(any(), any()); // 완제품이 다 덮으면 단일 재료 판정 0번
    }

    @Test
    @DisplayName("메뉴와 일치하는 대신할 상품이 있으면 애매한 상품은 자동으로 담지 않는다 (애매한 완제품 대신 일치하는 양념 + 모듬햄)")
    void 일치가_있으면_애매는_안_담는다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS' WHERE menu_key = ? AND product_id = ?", MENU, productIds.get("테스트전골"));

        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        assertThat(itemNames(view.menus().getFirst())).containsExactly("테스트전골양념", "테스트전골모듬햄");
    }

    @Test
    @DisplayName("일치하는 대신할 상품이 없으면 애매한 상품을 담는다")
    void 일치가_없으면_애매를_담는다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS' WHERE menu_key = ?", MENU);

        DraftView view = draftService.get(userId, draftService.create(userId, List.of(MENU)));

        assertThat(itemNames(view.menus().getFirst())).containsExactly("테스트전골");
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
    @DisplayName("알레르기가 바뀌면 고정한 상품도 거르고, 뺀 상품을 알려준다")
    void 알레르기가_바뀌면_고정한_상품도_거른다() {
        Long draftId = draftService.create(userId, List.of(MENU));
        MenuView before = draftService.get(userId, draftId).menus().getFirst();
        Long sausageSlot = slot(before, "테스트소시지").slotId();
        draftService.apply(userId, draftId, 1L, List.of(DraftChange.pin(sausageSlot, productIds.get("테스트소시지"))));

        DraftResult result = draftService.apply(userId, draftId, 2L, List.of(DraftChange.setAllergies(Set.of(MILK))));

        MenuView menu = result.view().menus().getFirst();
        assertThat(result.removedPinnedProductIds()).containsExactly(productIds.get("테스트소시지"));
        assertThat(slot(menu, "테스트소시지").state()).isEqualTo(SlotState.AUTO);
        assertThat(itemNames(menu)).doesNotContain("테스트소시지", "테스트전골");
        assertThat(result.view().allergenIds()).containsExactly(MILK);
        assertEverySlotCoveredOrUncovered(menu);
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
    @DisplayName("응답: 재료 목록에 구분·기준, 담긴 상품에 가격·판정, 완제품으로 담았다는 안내. 준비가 끝난 초안이다")
    void 응답에_재료_근거와_안내가_있다() {
        DraftResponse response = draftService.getDraft(userId, draftService.create(userId, List.of(MENU)));

        assertThat(response.status()).isEqualTo(DraftStatus.DRAFTING);
        DraftMenuResponse menu = response.menus().getFirst();
        assertThat(menu.ingredients()).extracting(DraftIngredientResponse::ingredient, DraftIngredientResponse::type,
                        DraftIngredientResponse::criteria)
                .contains(tuple("테스트햄", IngredientType.REQUIRED, "테스트햄 기준"),
                        tuple("테스트라면사리", IngredientType.PREFERENCE, "테스트라면사리 기준"));
        DraftItemResponse item = menu.items().getFirst();
        assertThat(item.name()).isEqualTo("테스트전골");
        assertThat(item.price()).isEqualTo(3000);
        assertThat(item.grade()).isEqualTo(DraftItemGrade.MATCH);
        assertThat(response.notices()).extracting(DraftNoticeResponse::type, DraftNoticeResponse::text)
                .containsExactly(tuple(DraftNoticeType.READY_MEAL,
                        "테스트전골은 완제품 테스트전골 하나로 담았어요. 직접 만들고 싶으면 직접 요리로 바꿀 수 있어요."),
                        tuple(DraftNoticeType.PREFERENCE_OFF, "테스트라면사리는 취향 재료라 담지 않았어요. 넣고 싶은 걸 골라 주세요."));
    }

    @Test
    @DisplayName("응답: 맞는 상품이 없어 애매한 완제품을 담으면 원래요리와 함께 비슷한 요리로 담았다고 알린다")
    void 애매한_상품은_원래요리와_함께_알린다() {
        jdbc.update("UPDATE ai_menu_fit SET fit = 'AMBIGUOUS', original_dish = '테스트볶음' WHERE menu_key = ?", MENU);

        DraftResponse response = draftService.getDraft(userId, draftService.create(userId, List.of(MENU)));

        DraftItemResponse item = response.menus().getFirst().items().getFirst();
        assertThat(item.grade()).isEqualTo(DraftItemGrade.AMBIGUOUS);
        assertThat(item.originalDish()).isEqualTo("테스트볶음");
        assertThat(response.notices()).extracting(DraftNoticeResponse::text)
                .contains("테스트전골과 맞는 상품이 없어 비슷한 요리로 담았어요: 테스트전골 (테스트볶음)");
    }

    @Test
    @DisplayName("변경 응답: 직접 요리로 바꾸면 양념·모듬햄을 묶음으로 알리고, 모듬햄에 들어 있는 고추장은 빼도 된다고 알린다")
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
                new DraftChangeRequest(DraftChangeType.SET_READY_MEAL_ALLOWED, null, menuId, null, false, null, null))));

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
                new DraftChangeRequest(DraftChangeType.SET_SLOT_STATE, ramen, null, SlotState.AUTO, null, null, null))));

        assertThat(response.notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.PREFERENCE_OFF);

        // 완제품에 라면사리가 들어 있다고 판정이 바뀐 경우
        jdbc.update("DELETE FROM ai_substitute WHERE menu_key = ? AND product_id = ?", MENU, productIds.get("테스트전골"));
        store.saveSubstitutes(MENU, Map.of(productIds.get("테스트전골"),
                Substitute.of(SubstituteKind.READY_MEAL, ids("테스트햄", "테스트소시지", "테스트고추장", "테스트고춧가루"), ids("테스트라면사리"))),
                SubstitutePrompt.VERSION, "test-model");
        DraftResponse off = draftService.updateDraft(userId, draftId, new DraftUpdateRequest(2L, List.of(
                new DraftChangeRequest(DraftChangeType.SET_SLOT_STATE, ramen, null, SlotState.OFF, null, null, null))));

        assertThat(off.notices()).extracting(DraftNoticeResponse::type).doesNotContain(DraftNoticeType.PREFERENCE_OFF);
    }

    @Test
    @DisplayName("변경 요청에 그 종류에 필요한 칸이 없으면 400")
    void 변경에_필요한_칸이_없으면_400() {
        Long draftId = draftService.create(userId, List.of(MENU));

        assertThatThrownBy(() -> draftService.updateDraft(userId, draftId, new DraftUpdateRequest(1L, List.of(
                new DraftChangeRequest(DraftChangeType.PIN, 1L, null, null, null, null, null)))))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._INVALID_DRAFT_CHANGE);
    }

    @Test
    @DisplayName("초안 담기: 상품이 장바구니에 담기고 초안은 끝난다. 두 번 담으면 404 (이미 담은 초안)")
    void 초안_담기() {
        Long draftId = draftService.create(userId, List.of(MENU));

        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L, null));

        assertThat(cart.items()).extracting(CartItemResponse::productName, CartItemResponse::quantity)
                .containsExactly(tuple("테스트전골", 1));
        assertThat(jdbc.queryForObject("SELECT status FROM ai_cart_draft WHERE id = ?", String.class, draftId)).isEqualTo("COMMITTED");
        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(2L, null)))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
        assertThatThrownBy(() -> draftService.get(userId, draftId))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_NOT_FOUND);
    }

    @Test
    @DisplayName("초안 담기: 장바구니에 이미 있으면 아무것도 바꾸지 않고 409 + 겹친 상품. 더하기를 고르면 수량이 더해진다")
    void 장바구니에_이미_있으면_묻는다() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 2)", userId, productIds.get("테스트전골"));
        Long draftId = draftService.create(userId, List.of(MENU));

        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(1L, null)))
                .isInstanceOfSatisfying(DraftCartConflictException.class, e -> assertThat(e.getErrorReasonHttpStatus().details())
                        .asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST)
                        .containsExactly(CartConflictItem.of(productIds.get("테스트전골"), "테스트전골", 2, 1)));
        assertThat(draftService.get(userId, draftId).status()).isEqualTo(DraftStatus.DRAFTING);

        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L, CartMergePolicy.ADD));

        assertThat(cart.items()).extracting(CartItemResponse::quantity).containsExactly(3);
    }

    @Test
    @DisplayName("초안 담기: 바꾸기를 고르면 장바구니 수량이 초안 수량이 된다. 본 버전이 아니면 409")
    void 바꾸기와_버전() {
        jdbc.update("INSERT INTO cart_item (user_id, product_id, quantity) VALUES (?, ?, 2)", userId, productIds.get("테스트전골"));
        Long draftId = draftService.create(userId, List.of(MENU));

        assertThatThrownBy(() -> commitService.commit(userId, draftId, new DraftCommitRequest(0L, CartMergePolicy.REPLACE)))
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L, CartMergePolicy.REPLACE));

        assertThat(cart.items()).extracting(CartItemResponse::quantity).containsExactly(1);
    }

    @Test
    @DisplayName("결제까지: 초안 → 담기 → 주문서 → 잔액 결제. 주문은 결제됨, 재고는 줄고, 장바구니는 비고, 잔액은 결제액만큼 준다")
    void 결제까지() {
        Long draftId = draftService.create(userId, List.of(MENU));
        CartResponse cart = commitService.commit(userId, draftId, new DraftCommitRequest(1L, null));
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 100000)", userId);
        jdbc.update("INSERT INTO wallet_ledger (user_id, type, amount, balance_after, ref_type, ref_id) "
                + "VALUES (?, 'CHARGE', 100000, 100000, 'WALLET_CHARGE', ?)", userId, userId);
        int stockBefore = jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productIds.get("테스트전골"));

        OrderResponse order = orderService.create(userId, new OrderCreateRequest(cart.items().stream()
                .map(i -> new OrderItemRequest(i.productId(), i.quantity())).toList()));
        PaymentResponse payment = paymentService.pay(userId, order.orderId(), new PaymentRequest(PaymentMethod.WALLET,
                cart.items().stream().map(CartItemResponse::cartItemId).toList()));

        assertThat(orderService.getOrder(userId, order.orderId()).status()).isEqualTo(OrderStatus.PAID);
        assertThat(payment.balanceAfter()).isEqualTo(100000 - order.totalAmount());
        assertThat(jdbc.queryForObject("SELECT quantity FROM stock WHERE product_id = ?", Integer.class, productIds.get("테스트전골")))
                .isEqualTo(stockBefore - 1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM cart_item WHERE user_id = ?", Integer.class, userId)).isZero();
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

    private Long user(String providerId) {
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, '테스트')", providerId);
        return jdbc.queryForObject("SELECT id FROM users WHERE provider = 'DUMMY' AND provider_id = ?", Long.class, providerId);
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
