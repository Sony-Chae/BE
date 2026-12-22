package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.ChatActionStatus;
import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * LLM 이 고른 동작을 지금 장바구니에 맞춰 검증하고 변경 목록으로 바꾼다 (LLM 은 판단, 코드는 검증만).
 *
 * <p>규칙
 * <ul>
 *   <li>재료는 지금 장바구니 칸의 재료 이름과 같아야 한다 (공백·괄호 무시). 없는 이름은 missing 으로 돌려준다.
 *       단 넣어 달라는 재료가 칸에 없고 사용자가 그 이름을 직접 말했으면 칸을 더한다 ({@link DraftChange.AddIngredient}).</li>
 *   <li>바로 적용 / 물어보기: 고른 재료 이름이 사용자 말에 그대로 있으면 바로 적용한다. LLM 이 넓은 말을 풀어 고른 재료
 *       ("채소" → 양파·대파) 가 하나라도 있으면 전부 물어본다. 직접 고른 상품이 있는데 완제품으로 바꾸는 것도 물어본다.</li>
 *   <li>장바구니 전체를 바꾸는 동작 (완제품으로·직접 요리로·처음 추천으로) 은 첫 번째 하나만 쓰고, 재료 동작보다 먼저 적용한다.</li>
 *   <li>LLM 이 짐작했다고 표시한 동작 (unsure) 이 장바구니를 바꾸면 물어본다.</li>
 *   <li>알레르기는 거르는 쪽이라 물어보지 않는다. 열량 낮게 켜기·끄기도 묻지 않는다 (말 한마디로 되돌릴 수 있다).</li>
 * </ul>
 *
 * @param results     동작마다 처리 결과 (답 문장용)
 * @param changes     적용할 (confirm 이면 확인 후 적용할) 변경
 * @param confirm     물어봐야 하면 true (아무것도 적용하지 않는다)
 * @param pinnedCount 완제품으로 바꿀 때 빠질 직접 고른 상품 수
 */
public record ChatPlan(List<ChatActionResult> results, List<DraftChange> changes, boolean confirm, int pinnedCount) {

    /** 장바구니가 있을 때 사용자 말 한 마디 */
    public static ChatPlan of(DraftView view, List<ChatAction> actions, String message, Resolution allergies) {
        return build(view, actions, message, allergies, false);
    }

    /**
     * 첫 요청의 조건 (장바구니를 꾸리기 전, 칸만 있을 때). 재료 동작과 직접 요리로만 쓰고 묻지 않는다
     * (첫 장바구니 전이고, 뺀 재료는 칩으로 다시 넣을 수 있다)
     */
    public static ChatPlan ofConditions(DraftView view, List<ChatAction> actions, String message) {
        List<ChatAction> allowed = actions.stream().filter(a -> a.type() == ChatActionType.EXCLUDE || a.type() == ChatActionType.HAVE
                || a.type() == ChatActionType.INCLUDE || a.type() == ChatActionType.COOK_MYSELF
                || a.type() == ChatActionType.LOW_CALORIE).toList();
        return build(view, allowed, message, Resolution.of(List.of()), true);
    }

    public boolean changed() {
        return !changes.isEmpty();
    }

    private static ChatPlan build(DraftView view, List<ChatAction> actions, String message, Resolution allergies, boolean beforeCart) {
        String said = normalize(message);
        Map<String, List<DraftView.SlotView>> slotsByName = new LinkedHashMap<>();
        view.menus().forEach(m -> m.slots().forEach(s -> slotsByName.computeIfAbsent(normalize(s.ingredient()), k -> new ArrayList<>()).add(s)));

        List<ChatActionResult> results = new ArrayList<>();
        List<DraftChange> wholeCart = new ArrayList<>();
        List<DraftChange> slotChanges = new ArrayList<>();
        List<DraftChange> allergyChanges = new ArrayList<>();
        Set<Long> touchedSlots = new HashSet<>();
        Set<String> addedNames = new HashSet<>();
        boolean wholeCartChosen = false;
        boolean inferred = false;
        boolean unsureChange = false;
        int pinnedCount = 0;

        // 장바구니 전체를 바꾸는 동작이 있으면 재료 동작은 지금 상태와 상관없이 적용한다 (먼저 다시 꾸리므로)
        boolean rebuilds = actions.stream().anyMatch(a -> isWholeCart(a.type()));
        for (ChatAction action : actions) {
            int changesBefore = wholeCart.size() + slotChanges.size() + allergyChanges.size();
            switch (action.type()) {
                case EXCLUDE, HAVE, INCLUDE -> {
                    List<String> found = new ArrayList<>();
                    List<String> missing = new ArrayList<>();
                    boolean any = false;
                    for (String target : action.targets()) {
                        List<DraftView.SlotView> slots = slotsByName.get(normalize(target));
                        if (slots == null) {
                            // 요리의 재료 목록에 없는 재료를 넣어 달라고 하면 칸을 더한다 (사용자가 직접 말한 이름만, 한 말에 몇 개까지)
                            boolean addable = action.type() == ChatActionType.INCLUDE && !view.menus().isEmpty()
                                    && said.contains(normalize(target)) && addedNames.size() < MAX_ADDED_INGREDIENTS
                                    && !normalize(target).isEmpty();
                            if (addable && addedNames.add(normalize(target))) {
                                slotChanges.add(DraftChange.addIngredient(view.menus().getFirst().draftMenuId(), target.strip()));
                                found.add(target.strip());
                                any = true;
                            } else if (!addedNames.contains(normalize(target))) {
                                missing.add(target);
                            }
                            continue;
                        }
                        String name = slots.getFirst().ingredient();
                        if (!found.contains(name)) {
                            found.add(name);
                        }
                        if (!said.contains(normalize(target)) && !said.contains(normalize(name))) {
                            inferred = true;
                        }
                        for (DraftView.SlotView slot : slots) {
                            SlotState to = targetState(action.type(), slot.state(), rebuilds);
                            if (to != null && touchedSlots.add(slot.slotId())) {
                                slotChanges.add(DraftChange.setSlotState(slot.slotId(), to));
                                any = true;
                            }
                        }
                    }
                    if (!found.isEmpty() || !missing.isEmpty()) {
                        results.add(ChatActionResult.of(action.type(), found.isEmpty() ? ChatActionStatus.NOT_FOUND
                                : any ? ChatActionStatus.APPLIED : ChatActionStatus.UNCHANGED, found, missing));
                    }
                }
                case ALTERNATIVES, BY_INGREDIENT -> {
                    // 대상이 없으면 (다른 완제품 등) 어디서 고르는지만 안내한다. 재료별로 보기는 처음 찾은 재료의 칸으로
                    List<String> missing = new ArrayList<>();
                    DraftView.SlotView found = null;
                    for (String target : action.targets()) {
                        List<DraftView.SlotView> slots = slotsByName.get(normalize(target));
                        if (slots == null) {
                            missing.add(target);
                        } else if (found == null) {
                            found = slots.getFirst();
                        }
                        if (action.type() == ChatActionType.ALTERNATIVES) {
                            break;
                        }
                    }
                    results.add(found != null ? ChatActionResult.ofSlot(action.type(), found.ingredient(), found.slotId())
                            : missing.isEmpty() ? ChatActionResult.of(action.type(), ChatActionStatus.INFO, List.of(), List.of())
                            : ChatActionResult.of(action.type(), ChatActionStatus.NOT_FOUND, List.of(), missing));
                }
                case PAY -> results.add(ChatActionResult.of(ChatActionType.PAY, ChatActionStatus.INFO, List.of(), List.of()));
                case READY_MEAL, COOK_MYSELF, RESET -> {
                    if (wholeCartChosen) {
                        continue;
                    }
                    wholeCartChosen = true;
                    List<DraftChange> changes = wholeCartChanges(view, action.type(), beforeCart);
                    if (action.type() == ChatActionType.READY_MEAL && !changes.isEmpty()) {
                        pinnedCount = (int) view.menus().stream().flatMap(m -> m.items().stream()).filter(DraftView.ItemView::pinned).count();
                    }
                    wholeCart.addAll(changes);
                    results.add(ChatActionResult.of(action.type(), action.type() == ChatActionType.READY_MEAL ? ChatActionStatus.INFO
                            : changes.isEmpty() ? ChatActionStatus.UNCHANGED : ChatActionStatus.APPLIED, List.of(), List.of()));
                }
                case ALLERGY -> {
                    if (action.targets().isEmpty()) {
                        continue;
                    }
                    Set<Long> ids = new HashSet<>(view.allergenIds());
                    boolean added = ids.addAll(allergies.allergenIds());
                    List<String> names = allergies.allergens().stream().map(a -> a.getName()).toList();
                    if (added) {
                        allergyChanges.add(DraftChange.setAllergies(ids));
                    }
                    results.add(ChatActionResult.of(ChatActionType.ALLERGY, names.isEmpty() ? ChatActionStatus.NOT_FOUND
                            : added ? ChatActionStatus.APPLIED : ChatActionStatus.UNCHANGED, names, allergies.unsupported()));
                }
                case LOW_CALORIE, NORMAL_CALORIE -> {
                    // 열량 낮게 켜기·끄기: 이미 그 상태면 바꾸지 않는다. 한 말에 둘 다 있으면 처음 것만
                    boolean to = action.type() == ChatActionType.LOW_CALORIE;
                    boolean already = allergyChanges.stream().anyMatch(c -> c instanceof DraftChange.SetLowCalorie);
                    if (already) {
                        continue;
                    }
                    if (view.lowCalorie() != to) {
                        allergyChanges.add(DraftChange.setLowCalorie(to));
                    }
                    results.add(ChatActionResult.of(action.type(), view.lowCalorie() != to ? ChatActionStatus.APPLIED
                            : ChatActionStatus.UNCHANGED, List.of(), List.of()));
                }
                case NEW_MENU -> {
                    if (!action.targets().isEmpty()) {
                        results.add(ChatActionResult.of(ChatActionType.NEW_MENU, ChatActionStatus.INFO, action.targets(), List.of()));
                    }
                }
                case UNSUPPORTED -> results.add(ChatActionResult.of(ChatActionType.UNSUPPORTED, ChatActionStatus.INFO, List.of(), List.of()));
            }
            boolean changedHere = wholeCart.size() + slotChanges.size() + allergyChanges.size() > changesBefore;
            unsureChange |= action.unsure() && changedHere && action.type() != ChatActionType.ALLERGY
                    && action.type() != ChatActionType.LOW_CALORIE && action.type() != ChatActionType.NORMAL_CALORIE;
        }

        List<DraftChange> changes = new ArrayList<>(wholeCart);
        changes.addAll(slotChanges);
        changes.addAll(allergyChanges);
        boolean confirm = !beforeCart && (inferred && !slotChanges.isEmpty() || pinnedCount > 0 || unsureChange);
        if (confirm) {
            results = results.stream().map(ChatActionResult::proposed).toList();
        }
        return new ChatPlan(List.copyOf(results), List.copyOf(changes), confirm, pinnedCount);
    }

    private static boolean isWholeCart(ChatActionType type) {
        return type == ChatActionType.RESET; // 장바구니 전체를 다시 꾸리는 동작
    }

    /** 바꿀 칸 상태. 이미 그 상태면 null (다시 꾸리는 중이면 늘 적용) */
    private static SlotState targetState(ChatActionType type, SlotState current, boolean rebuilds) {
        SlotState to = switch (type) {
            case EXCLUDE -> SlotState.EXCLUDED;
            case HAVE -> SlotState.HOME;
            default -> SlotState.AUTO;
        };
        if (rebuilds) {
            return to;
        }
        if (type == ChatActionType.INCLUDE) {
            return current == SlotState.OFF || current == SlotState.HOME || current == SlotState.EXCLUDED ? to : null;
        }
        return current == to ? null : to;
    }

    /**
     * 완제품으로: 바꾸지 않는다 — 완제품은 화면의 [완제품 보기] 에서 직접 더 담는다 (2026-12-21, 결과는 INFO).
     * 직접 요리로: 담긴 완제품을 뺀다. 따로 더 담은 완제품은 그 상품만 빼고, 예전에 자동으로 담긴 완제품은 재료로 다시 꾸린다
     * (직접 고른 완제품이면 고정을 먼저 푼다). 첫 요청 조건이면 할 일이 없다 (처음부터 재료로 꾸린다). 처음 추천으로: 모든 메뉴
     */
    private static List<DraftChange> wholeCartChanges(DraftView view, ChatActionType type, boolean beforeCart) {
        List<DraftChange> changes = new ArrayList<>();
        switch (type) {
            case READY_MEAL -> { }
            case COOK_MYSELF -> view.menus().forEach(m -> {
                List<DraftView.ItemView> readyMeals = m.items().stream().filter(i -> i.kind() == DraftItemKind.READY_MEAL).toList();
                readyMeals.stream().filter(i -> i.slotIds().isEmpty()).forEach(i -> changes.add(DraftChange.removeItem(i.productId())));
                List<DraftView.ItemView> covering = readyMeals.stream().filter(i -> !i.slotIds().isEmpty()).toList();
                if (!beforeCart && !covering.isEmpty()) {
                    covering.stream().filter(DraftView.ItemView::pinned).forEach(i -> changes.add(DraftChange.unpin(i.slotIds().getFirst())));
                    changes.add(DraftChange.setReadyMealAllowed(m.draftMenuId(), false));
                }
            });
            default -> view.menus().forEach(m -> changes.add(DraftChange.resetMenu(m.draftMenuId())));
        }
        return changes;
    }

    /** 한 말에 더할 수 있는 재료 칸 수 (칸마다 LLM 판정이 붙는다) */
    private static final int MAX_ADDED_INGREDIENTS = 3;

    /** 재료 이름 비교용 (공백·괄호 안 말을 뺀다) */
    public static String normalizeName(String s) {
        return normalize(s);
    }

    /** 이 계획이 더하는 재료 이름 (사용자가 말한 그대로) */
    public List<String> addedIngredients() {
        return changes.stream().filter(DraftChange.AddIngredient.class::isInstance)
                .map(c -> ((DraftChange.AddIngredient) c).ingredient()).toList();
    }

    /** 공백·괄호 안 말을 뺀다 ("대파 (빠짐)" → "대파") */
    static String normalize(String s) {
        return s == null ? "" : s.replaceAll("\\([^)]*\\)", "").replaceAll("\\s+", "");
    }
}
