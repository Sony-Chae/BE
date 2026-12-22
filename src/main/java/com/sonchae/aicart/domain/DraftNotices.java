package com.sonchae.aicart.domain;

import java.util.LinkedHashMap;
import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftNoticeType;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 초안 상태로 안내 문구를 만든다 (LLM 없이 정해진 문장). 순수 로직이다.
 * <p>근거는 초안 (칸·담긴 상품) 과 담긴 상품의 저장된 판정뿐이다. 사용자가 고정한 상품에는 "자동으로 담았다" 류 안내를 붙이지 않는다.
 */
public final class DraftNotices {

    /**
     * 담긴 상품 하나의 근거.
     *
     * @param grade            판정 (모르면 null)
     * @param originalDish     대신할 상품이 원래 무슨 요리용인지 (없으면 null)
     * @param containedSlotIds 이 상품에 들어 있지만 따로 담는 칸 (대체 판정의 "들어 있음")
     */
    public record ItemBasis(DraftItemGrade grade, String originalDish, List<Long> containedSlotIds) {

        public static ItemBasis of(DraftItemGrade grade, String originalDish, List<Long> containedSlotIds) {
            return new ItemBasis(grade, originalDish, List.copyOf(containedSlotIds));
        }
    }

    /**
     * 열량 낮게로 바뀐 재료 하나: 열량을 안 따졌으면 담았을 상품(fromKcal) 대신 지금 담긴 상품(toKcal). 100g당 kcal.
     * fromKcal 이 null 이면 원래 담았을 상품에 열량 표시가 없었다 (확인할 수 있는 상품으로 바꾼 것)
     */
    public record CalorieSwap(Long draftMenuId, Long slotId, Long productId, String ingredient, Integer fromKcal, int toKcal) {

        public static CalorieSwap of(Long draftMenuId, Long slotId, Long productId, String ingredient, Integer fromKcal, int toKcal) {
            return new CalorieSwap(draftMenuId, slotId, productId, ingredient, fromKcal, toKcal);
        }
    }

    private DraftNotices() {
    }

    /**
     * @param basis        메뉴 id → 상품 id → 근거
     * @param removedNames 이번 변경에서 알레르기·품절로 뺀 고정 상품 이름
     */
    public static List<DraftNotice> build(DraftView view, Map<Long, Map<Long, ItemBasis>> basis, List<String> removedNames) {
        return build(view, basis, removedNames, Map.of());
    }

    /** @param readyMealAbsences 메뉴 id → 완제품이 없는 이유 (완제품이 담긴 메뉴·완제품 후보가 없는 메뉴는 없음) */
    public static List<DraftNotice> build(DraftView view, Map<Long, Map<Long, ItemBasis>> basis, List<String> removedNames,
                                          Map<Long, ReadyMealAbsence> readyMealAbsences) {
        return build(view, basis, removedNames, readyMealAbsences, Map.of());
    }

    /** @param missingStatus 담지 못한 칸 id → 이유. 없는 칸은 "맞는 상품을 찾지 못했어요" */
    public static List<DraftNotice> build(DraftView view, Map<Long, Map<Long, ItemBasis>> basis, List<String> removedNames,
                                          Map<Long, ReadyMealAbsence> readyMealAbsences, Map<Long, CandidateStatus> missingStatus) {
        return build(view, basis, removedNames, readyMealAbsences, missingStatus, List.of());
    }

    /** @param calorieSwaps 열량 낮게로 실제로 상품이 바뀐 재료 (열량 낮게가 꺼져 있으면 쓰지 않는다) */
    public static List<DraftNotice> build(DraftView view, Map<Long, Map<Long, ItemBasis>> basis, List<String> removedNames,
                                          Map<Long, ReadyMealAbsence> readyMealAbsences, Map<Long, CandidateStatus> missingStatus,
                                          List<CalorieSwap> calorieSwaps) {
        List<DraftNotice> notices = new ArrayList<>();
        removedNames.forEach(name -> notices.add(DraftNotice.of(DraftNoticeType.REMOVED_PINNED, null, List.of(), null,
                Josa.eunNeun(name) + " 알레르기나 품절로 장바구니에서 뺐어요.")));
        if (!view.status().editable()) {
            return notices;
        }
        if (view.lowCalorie()) {
            // 재료마다: 실제로 바뀐 것만 말한다. 바뀐 게 없으면 그렇다고 한 줄
            calorieSwaps.forEach(s -> notices.add(DraftNotice.of(DraftNoticeType.LOW_CALORIE, s.draftMenuId(), List.of(s.slotId()),
                    s.productId(), s.fromKcal() == null
                            ? Josa.eunNeun(s.ingredient()) + " 열량을 확인할 수 있는 상품 중 가장 낮은 100g당 " + s.toKcal()
                                    + "kcal 상품으로 골랐어요."
                            : Josa.eunNeun(s.ingredient()) + " 100g당 " + s.fromKcal() + "kcal 상품 대신 " + s.toKcal()
                                    + "kcal 상품으로 골랐어요.")));
            if (calorieSwaps.isEmpty()) {
                notices.add(DraftNotice.of(DraftNoticeType.LOW_CALORIE, null, List.of(), null,
                        "다이어트 중이라고 하셨지만 열량이 더 낮은 상품으로 바꿀 재료가 없어 그대로 담았어요. "
                                + "열량 표시가 없는 상품은 비교하지 못해요."));
            }
        }
        for (DraftView.MenuView menu : view.menus()) {
            notices.addAll(ofMenu(menu, basis.getOrDefault(menu.draftMenuId(), Map.of()), readyMealAbsences.get(menu.draftMenuId()),
                    missingStatus));
        }
        return notices;
    }

    /** 담지 못한 칸의 이유 → 안내 끝말 (같은 이유끼리 한 문장) */
    private static final Map<CandidateStatus, String> MISSING_TEXT = Map.of(
            CandidateStatus.ALL_EXCLUDED_BY_ALLERGY, " 알레르기 성분이 든 상품뿐이라 담지 않았어요.",
            CandidateStatus.NEEDS_CONFIRMATION, " 알레르기 표시가 없는 상품뿐이라 담지 않았어요.",
            CandidateStatus.OUT_OF_STOCK, " 모두 품절이라 담지 않았어요.");

    private static List<DraftNotice> ofMenu(DraftView.MenuView menu, Map<Long, ItemBasis> basis, ReadyMealAbsence readyMealAbsence,
                                            Map<Long, CandidateStatus> missingStatus) {
        List<DraftNotice> notices = new ArrayList<>();
        Map<Long, DraftView.SlotView> slots = menu.slots().stream()
                .collect(Collectors.toMap(DraftView.SlotView::slotId, s -> s));

        Map<String, List<Long>> byText = new LinkedHashMap<>();
        for (Long slotId : menu.uncoveredSlotIds()) {
            String text = MISSING_TEXT.getOrDefault(missingStatus.get(slotId), " 맞는 상품을 찾지 못했어요.");
            byText.computeIfAbsent(text, k -> new ArrayList<>()).add(slotId);
        }
        byText.forEach((text, slotIds) -> notices.add(DraftNotice.of(DraftNoticeType.MISSING_INGREDIENT, menu.draftMenuId(), slotIds, null,
                Josa.eunNeun(names(slotIds, slots)) + text)));
        for (DraftView.ItemView item : menu.items()) {
            ItemBasis b = basis.get(item.productId());
            if (item.pinned() || item.kind() == DraftItemKind.SINGLE || b == null || b.grade() != DraftItemGrade.AMBIGUOUS) {
                continue;
            }
            String product = b.originalDish() == null ? item.name() : item.name() + " (" + b.originalDish() + ")";
            notices.add(DraftNotice.of(DraftNoticeType.SIMILAR_DISH, menu.draftMenuId(), item.slotIds(), item.productId(),
                    Josa.waGwa(menu.menuName()) + " 맞는 상품이 없어 비슷한 요리로 담았어요: " + product));
        }
        for (DraftView.ItemView item : menu.items()) {
            if (!item.pinned() && item.kind() == DraftItemKind.READY_MEAL) {
                // 완제품만 담겼을 때만 "하나로" (다른 상품과 같이 담기면 대신한 재료를 말한다)
                boolean alone = menu.items().size() == 1;
                String text = alone
                        ? Josa.eunNeun(menu.menuName()) + " 완제품 " + item.name() + " 하나로 담았어요. 직접 만들고 싶으면 말씀해 주세요."
                        : Josa.eunNeun(names(item.slotIds(), slots)) + " 완제품 " + Josa.euroRo(item.name()) + " 대신했어요.";
                notices.add(DraftNotice.of(DraftNoticeType.READY_MEAL, menu.draftMenuId(), item.slotIds(), item.productId(), text));
            }
        }
        if (readyMealAbsence != null) {
            notices.add(DraftNotice.of(DraftNoticeType.READY_MEAL_ABSENT, menu.draftMenuId(), List.of(), null,
                    readyMealAbsenceText(menu.menuName(), readyMealAbsence)));
        }
        for (DraftView.ItemView item : menu.items()) {
            if (!item.pinned() && item.kind() == DraftItemKind.PARTIAL) {
                notices.add(DraftNotice.of(DraftNoticeType.PARTIAL, menu.draftMenuId(), item.slotIds(), item.productId(),
                        Josa.eunNeun(names(item.slotIds(), slots)) + " " + item.name() + " 하나로 담았어요."));
            }
        }
        for (DraftView.ItemView item : menu.items()) {
            ItemBasis b = basis.get(item.productId());
            if (b == null) {
                continue;
            }
            Set<Long> elsewhere = coveredByOthers(menu, item.productId());
            List<Long> contained = b.containedSlotIds().stream().filter(elsewhere::contains).toList();
            if (!contained.isEmpty()) {
                // 따로 더 담은 완제품 (칸을 덮지 않는다): 재료와 겹쳐 담겼다고 알리고, 뺄지는 사용자가 정한다
                boolean extraReadyMeal = item.kind() == DraftItemKind.READY_MEAL && item.slotIds().isEmpty();
                String text = extraReadyMeal
                        ? Josa.eunNeun(names(contained, slots)) + " 완제품 " + Josa.euroRo(item.name()) + " 대신할 수 있어요. 겹치면 재료를 빼 주세요."
                        : Josa.eunNeun(names(contained, slots)) + " " + item.name() + "에 들어 있어서 빼도 돼요.";
                notices.add(DraftNotice.of(DraftNoticeType.CONTAINED, menu.draftMenuId(), contained, item.productId(), text));
            }
        }
        Set<Long> containedInItems = new HashSet<>();
        basis.values().forEach(b -> containedInItems.addAll(b.containedSlotIds()));
        List<Long> preferenceOff = menu.slots().stream()
                .filter(s -> s.optional() && !s.basic() && s.state() == SlotState.OFF && !containedInItems.contains(s.slotId()))
                .map(DraftView.SlotView::slotId)
                .toList();
        if (!preferenceOff.isEmpty()) {
            notices.add(DraftNotice.of(DraftNoticeType.PREFERENCE_OFF, menu.draftMenuId(), preferenceOff, null,
                    Josa.eunNeun(names(preferenceOff, slots)) + " 취향 재료라 담지 않았어요. 넣고 싶은 걸 골라 주세요."));
        }
        List<Long> atHome = menu.slots().stream().filter(s -> s.state() == SlotState.HOME).map(DraftView.SlotView::slotId).toList();
        if (!atHome.isEmpty()) {
            notices.add(DraftNotice.of(DraftNoticeType.AT_HOME, menu.draftMenuId(), atHome, null,
                    Josa.eunNeun(names(atHome, slots)) + " 집에 있다고 하셔서 담지 않았어요."));
        }
        List<Long> excluded = menu.slots().stream()
                .filter(s -> s.state() == SlotState.EXCLUDED
                        || !s.optional() && !s.basic() && s.state() == SlotState.OFF && !containedInItems.contains(s.slotId()))
                .map(DraftView.SlotView::slotId)
                .toList();
        if (!excluded.isEmpty()) {
            notices.add(DraftNotice.of(DraftNoticeType.EXCLUDED, menu.draftMenuId(), excluded, null,
                    Josa.eunNeun(names(excluded, slots)) + " 빼기로 해서 담지 않았어요."));
        }
        List<Long> basicOff = menu.slots().stream()
                .filter(s -> s.basic() && s.state() == SlotState.OFF)
                .map(DraftView.SlotView::slotId)
                .toList();
        if (!basicOff.isEmpty()) {
            notices.add(DraftNotice.of(DraftNoticeType.BASIC_SEASONING, menu.draftMenuId(), basicOff, null,
                    Josa.eunNeun(names(basicOff, slots)) + " 담지 않았어요. 집에 없으면 추가해 주세요."));
        }
        return notices;
    }

    /** "부대찌개 완제품은 알레르기 성분이 들어 있거나 알레르기 표시가 없어 담지 못했어요. 그래서 재료로 담았어요." */
    static String readyMealAbsenceText(String menuName, ReadyMealAbsence absence) {
        if (absence.cookMyself()) {
            return "직접 요리하신다고 해서 완제품 없이 재료로 담았어요. 완제품을 원하면 말씀해 주세요.";
        }
        List<String[]> reasons = new ArrayList<>();   // {이어 쓰는 말, 끝맺는 말}
        if (absence.allergy()) {
            reasons.add(new String[]{"알레르기 성분이 들어 있거나", "알레르기 성분이 들어 있어"});
        }
        if (absence.unconfirmed()) {
            reasons.add(new String[]{"알레르기 표시가 없거나", "알레르기 표시가 없어"});
        }
        if (absence.outOfStock()) {
            reasons.add(new String[]{"품절이거나", "품절이라"});
        }
        StringBuilder why = new StringBuilder();
        for (int i = 0; i < reasons.size(); i++) {
            why.append(i == reasons.size() - 1 ? reasons.get(i)[1] : reasons.get(i)[0] + " ");
        }
        return menuName + " 완제품은 " + why + " 담지 못했어요. 그래서 재료로 담았어요.";
    }

    /** 다른 상품이 덮는 칸 */
    private static Set<Long> coveredByOthers(DraftView.MenuView menu, Long productId) {
        Set<Long> covered = new HashSet<>();
        menu.items().stream().filter(i -> !i.productId().equals(productId)).forEach(i -> covered.addAll(i.slotIds()));
        return covered;
    }

    private static String names(List<Long> slotIds, Map<Long, DraftView.SlotView> slots) {
        return slotIds.stream().map(slots::get).filter(Objects::nonNull).map(DraftView.SlotView::ingredient)
                .collect(Collectors.joining("·"));
    }
}
