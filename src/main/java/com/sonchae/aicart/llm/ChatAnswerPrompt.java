package com.sonchae.aicart.llm;

import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.IngredientType;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.controller.dto.response.DraftIngredientResponse;
import com.sonchae.aicart.controller.dto.response.DraftMenuResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 대화 답하기 프롬프트와 도구가 돌려줄 내용. 동작 고르기 ({@link ChatActionPrompt}) 가 고를 동작이 없는 말
 * (질문·잡담·할 수 없는 요청) 에만 쓴다. LLM 은 필요할 때 도구로 장바구니·재료를 조회하고 조회한 내용으로 답한다.
 *
 * <p>도구는 읽기만 한다. 장바구니를 바꾸는 건 지금처럼 동작 고르기 → ChatPlan → updateDraft 한 곳이다.
 * 도구 결과는 저장된 사실 (담긴 상품·판정·열량·재료 기준·못 담은 이유) 만 담는다. 상품을 고른 순서 규칙은 넣지 않는다.
 */
public final class ChatAnswerPrompt {

    public static final String VERSION = "chat-answer-v1";
    public static final String TEMPLATE = "prompts/ai-cart/chat-answer-v1.txt";
    /** 답은 세 문장 안쪽이지만 도구 호출 턴도 이 한도를 쓴다 */
    public static final int MAX_TOKENS = 600;
    /** 메시지마다 부를 수 있는 호출이라 싼 모델 (동작 고르기와 같음) */
    public static final String MODEL = ChatActionPrompt.MODEL;

    public static final String CART_TOOL = "get_cart";
    public static final String CART_TOOL_DESCRIPTION =
            "지금 장바구니를 조회한다. 요리마다 담긴 상품(이름, 판매가, 수량, 맡은 재료, 이 요리에 맞는 정도의 판정, 100g당 열량), "
                    + "적용한 조건(알레르기, 열량 낮게), 담지 못한 재료와 그 이유를 돌려준다.";
    public static final String INGREDIENTS_TOOL = "get_ingredients";
    public static final String INGREDIENTS_TOOL_DESCRIPTION =
            "요리마다 재료 목록을 조회한다. 재료 이름, 구분(필수 재료·취향 재료·기본 조미료), 지금 상태(담음·안 담음·집에 있음·뺌 등), "
                    + "그 재료의 상품을 고를 때 쓴 기준을 돌려준다.";

    private ChatAnswerPrompt() {
    }

    public static String user(String message) {
        return "사용자: " + message.strip();
    }

    /* ---------- 도구 결과 (JSON 으로 바뀌어 LLM 에게 간다) ---------- */

    public record Cart(List<CartMenu> menus, List<String> allergies, boolean lowCalorie) {
    }

    public record CartMenu(String menu, List<CartItem> items, List<Missing> missing) {
    }

    /** @param covers 이 상품이 맡은 재료, contains 들어 있지만 따로 담는 재료 */
    public record CartItem(String name, Integer salePrice, int quantity, String kind, List<String> covers, List<String> contains,
                           String grade, String originalDish, Integer kcalPer100, boolean pickedByUser) {
    }

    public record Missing(String ingredient, String reason) {
    }

    public record Ingredients(List<MenuIngredients> menus) {
    }

    public record MenuIngredients(String menu, List<Ingredient> ingredients) {
    }

    public record Ingredient(String name, String type, String state, String criteria) {
    }

    /** @param allergenNames 알레르기 id → 이름 (23종) */
    public static Cart cart(DraftResponse draft, Map<Long, String> allergenNames) {
        List<CartMenu> menus = draft.menus().stream().map(ChatAnswerPrompt::cartMenu).toList();
        List<String> allergies = draft.allergenIds().stream().map(id -> allergenNames.getOrDefault(id, "알 수 없음")).sorted().toList();
        return new Cart(menus, allergies, draft.lowCalorie());
    }

    public static Ingredients ingredients(DraftResponse draft) {
        return new Ingredients(draft.menus().stream()
                .map(m -> new MenuIngredients(m.menuName(), m.ingredients().stream()
                        .map(i -> new Ingredient(i.ingredient(), type(i.type()), state(i.state()), i.criteria()))
                        .toList()))
                .toList());
    }

    private static CartMenu cartMenu(DraftMenuResponse menu) {
        Map<Long, String> names = menu.ingredients().stream()
                .collect(Collectors.toMap(DraftIngredientResponse::slotId, DraftIngredientResponse::ingredient, (a, b) -> a));
        Function<List<Long>, List<String>> toNames = ids -> ids.stream().map(names::get).filter(n -> n != null).toList();
        List<CartItem> items = menu.items().stream()
                .map(i -> new CartItem(i.name(), i.salePrice(), i.quantity(), kind(i.kind()), toNames.apply(i.slotIds()),
                        toNames.apply(i.containedSlotIds()), grade(i.grade()), i.originalDish(), i.kcalPer100(), i.pinned()))
                .toList();
        List<Missing> missing = menu.missingSlots().stream()
                .map(s -> new Missing(names.getOrDefault(s.slotId(), "?"), missing(s.status(), s.unconfirmedCount())))
                .toList();
        return new CartMenu(menu.menuName(), items, missing);
    }

    private static String kind(DraftItemKind kind) {
        return switch (kind) {
            case SINGLE -> "재료 하나짜리 상품";
            case PARTIAL -> "여러 재료를 대신하는 묶음·양념";
            case READY_MEAL -> "완제품";
        };
    }

    private static String grade(DraftItemGrade grade) {
        if (grade == null) {
            return null;
        }
        return switch (grade) {
            case REPRESENTATIVE -> "대표: 이 요리에 가장 흔히 쓰는 형태";
            case MATCH -> "맞음";
            case AMBIGUOUS -> "애매: 비슷한 다른 요리용이거나 기준에서 조금 벗어남";
        };
    }

    private static String type(IngredientType type) {
        return switch (type) {
            case REQUIRED -> "필수 재료 (처음부터 담음)";
            case PREFERENCE -> "취향 재료 (더 넣으면 좋은 사리·토핑, 처음엔 안 담음)";
            case BASIC_SEASONING -> "기본 조미료 (집에 흔히 있어 처음엔 안 담음)";
        };
    }

    private static String state(SlotState state) {
        return switch (state) {
            case AUTO -> "담음";
            case DIY -> "담음 (재료 하나짜리 상품으로 직접)";
            case PINNED -> "담음 (사용자가 고른 상품)";
            case HOME -> "집에 있음";
            case OFF -> "안 담음";
            case EXCLUDED -> "사용자가 빼 달라고 함";
        };
    }

    private static String missing(CandidateStatus status, int unconfirmedCount) {
        return switch (status) {
            case NOT_IN_CATALOG, NO_FIT, AVAILABLE -> "우리 마트에 맞는 상품이 없음";
            case OUT_OF_STOCK -> "맞는 상품이 모두 품절";
            case ALL_EXCLUDED_BY_ALLERGY -> "맞는 상품에 모두 알레르기 성분이 들어 있음";
            case NEEDS_CONFIRMATION -> "알레르기 표시가 없어 확인할 수 없는 상품뿐 (" + unconfirmedCount + "개 뺌)";
            case ALL_EXCLUDED_BY_REQUEST -> "사용자가 뺀 상품뿐";
        };
    }
}
