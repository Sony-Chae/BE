package com.sonchae.aicart.service;

import com.sonchae.aicart.domain.DraftNotices.CalorieSwap;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.aicart.domain.IngredientCandidates;
import com.sonchae.aicart.controller.dto.response.DraftMissingSlotResponse;
import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.controller.dto.response.DraftReadyMealResponse;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.controller.dto.response.DraftIngredientResponse;
import com.sonchae.aicart.controller.dto.response.DraftItemResponse;
import com.sonchae.aicart.controller.dto.response.DraftMenuResponse;
import com.sonchae.aicart.controller.dto.response.DraftNoticeResponse;
import com.sonchae.aicart.controller.dto.response.DraftRemovedItemResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.domain.DraftNotices;
import com.sonchae.aicart.domain.DraftRemoval;
import com.sonchae.aicart.domain.DraftNotices.ItemBasis;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.aicart.domain.MenuFitJudgement;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.llm.MenuFitPrompt;
import com.sonchae.aicart.llm.MenuIngredientPrompt;
import com.sonchae.aicart.llm.SubstitutePrompt;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 초안을 화면 응답으로 바꾼다: 재료 목록 (구분·기준), 담긴 상품 (가격·판정·원래요리·들어 있는 칸), 안내 문구.
 * <p>근거는 저장된 판정에서 읽기만 한다 (LLM 을 부르지 않는다). 판정 버전이 바뀌어 저장본이 없으면 그 근거만 비운다.
 */
@Component
@RequiredArgsConstructor
public class AiCartDraftResponder {

    private final AiCartResultStore resultStore;
    private final FitJudgementService fitJudgementService;
    private final ProductMapper productMapper;
    private final AiCartAllergyService allergyService;
    private final IngredientCandidateService candidateService;

    public DraftResponse respond(DraftView view, List<Long> removedPinnedProductIds) {
        return respond(view, removedPinnedProductIds, List.of(), List.of());
    }

    /** 변경 응답: 빠진 상품과 이유, 새로 담긴 상품을 함께 */
    public DraftResponse respond(DraftView view, List<Long> removedPinnedProductIds, List<DraftRemoval> removals,
                                 List<Long> addedProductIds) {
        Set<Long> productIds = new LinkedHashSet<>(removedPinnedProductIds);
        removals.forEach(r -> productIds.add(r.productId()));
        view.menus().forEach(m -> m.items().forEach(i -> productIds.add(i.productId())));
        Map<Long, IngredientCandidateRow> products = productIds.isEmpty() ? Map.of()
                : productMapper.findCandidatesByIds(List.copyOf(productIds)).stream()
                        .collect(Collectors.toMap(IngredientCandidateRow::getId, Function.identity(), (a, b) -> a));

        Map<Long, Map<Long, ItemBasis>> basis = new HashMap<>();
        Map<Long, CandidateStatus> missingStatus = new HashMap<>();
        AllergyFilter filter = allergyService.filterOf(view.allergenIds());
        List<DraftMenuResponse> menus = new ArrayList<>();
        for (DraftView.MenuView menu : view.menus()) {
            String menuKey = MenuIngredientService.menuKey(menu.menuName());
            Map<Long, MenuIngredient> ingredients = menu.slots().isEmpty() ? Map.of()
                    : resultStore.findMenuIngredients(menuKey, MenuIngredientPrompt.VERSION).stream()
                            .collect(Collectors.toMap(MenuIngredient::id, Function.identity(), (a, b) -> a));
            Map<Long, ItemBasis> menuBasis = basisOf(menu, menuKey, ingredients);
            basis.put(menu.draftMenuId(), menuBasis);
            menus.add(DraftMenuResponse.of(menu.draftMenuId(), menu.menuName(), menu.readyMealAllowed(),
                    menu.slots().stream().map(s -> DraftIngredientResponse.of(s, criteriaOf(ingredients.get(s.menuIngredientId()))))
                            .toList(),
                    menu.items().stream().map(i -> DraftItemResponse.of(i, products.get(i.productId()), menuBasis.get(i.productId())))
                            .toList(),
                    menu.uncoveredSlotIds(), missingSlots(menu, filter, missingStatus),
                    view.status().editable() ? readyMeals(menu, menuKey, filter, view.lowCalorie()) : List.of()));
        }
        List<String> removedNames = removedPinnedProductIds.stream()
                .map(id -> products.containsKey(id) ? products.get(id).getName() : "고정한 상품")
                .toList();
        List<CalorieSwap> calorieSwaps = view.lowCalorie() && view.status().editable() ? calorieSwaps(view, filter, products) : List.of();
        List<DraftNoticeResponse> notices = DraftNotices.build(view, basis, removedNames, Map.of(), missingStatus, calorieSwaps).stream()
                .map(DraftNoticeResponse::from).toList();
        List<DraftRemovedItemResponse> removedItems = removals.stream()
                .map(r -> DraftRemovedItemResponse.of(r.draftMenuId(), r.productId(),
                        products.containsKey(r.productId()) ? products.get(r.productId()).getName() : null, r.reason()))
                .toList();
        return DraftResponse.of(view.draftId(), view.status(), view.version(), view.allergenIds(), view.lowCalorie(), menus, notices,
                removedPinnedProductIds, removedItems, addedProductIds);
    }

    /**
     * 열량 낮게로 실제로 바뀐 재료: 자동으로 고른 낱개 상품마다, 열량을 안 따졌으면 담았을 상품(후보 맨 앞)과 견줘
     * 지금 상품이 더 낮거나, 원래 상품에 열량 표시가 없어 확인할 수 있는 상품으로 바꿨을 때. 저장된 판정만 쓴다 (LLM 없음). 직접 고른 상품(고정)은 말하지 않는다
     */
    private List<CalorieSwap> calorieSwaps(DraftView view, AllergyFilter filter, Map<Long, IngredientCandidateRow> products) {
        List<CalorieSwap> swaps = new ArrayList<>();
        for (DraftView.MenuView menu : view.menus()) {
            Map<Long, DraftView.SlotView> slots = menu.slots().stream()
                    .collect(Collectors.toMap(DraftView.SlotView::slotId, Function.identity(), (a, b) -> a));
            for (DraftView.ItemView item : menu.items()) {
                DraftView.SlotView slot = item.slotIds().size() == 1 ? slots.get(item.slotIds().getFirst()) : null;
                IngredientCandidateRow picked = products.get(item.productId());
                if (item.pinned() || item.kind() != DraftItemKind.SINGLE || slot == null || slot.menuIngredientId() == null
                        || picked == null || picked.getKcalPer100() == null) {
                    continue;
                }
                IngredientCandidateRow normal;
                try {
                    normal = candidateService.coverStatus(slot.menuIngredientId(), filter).ranked().stream().findFirst()
                            .map(c -> c.product()).orElse(null);
                } catch (GeneralException e) { // 재료 목록 버전이 바뀌어 그 재료가 없다
                    normal = null;
                }
                if (normal == null || normal.getId().equals(item.productId())
                        || normal.getKcalPer100() != null && normal.getKcalPer100() <= picked.getKcalPer100()) {
                    continue;
                }
                swaps.add(CalorieSwap.of(menu.draftMenuId(), slot.slotId(), item.productId(), slot.ingredient(),
                        normal.getKcalPer100(), picked.getKcalPer100()));
            }
            bundleCalorieSwaps(menu, slots, filter, products, swaps);
        }
        return swaps;
    }

    /**
     * 열량 낮게로 바뀐 묶음 (양념·재료 묶음): 같은 재료들을 대신하고 메뉴 적합도도 같은 묶음 중, 열량을 안 따졌으면 담았을
     * 묶음 (이름 짧은 순의 맨 앞 — 칸 채우기와 같은 순서) 과 견준다. 저장된 판정만 쓴다 (LLM 없음). 직접 고른 묶음은 말하지 않는다
     */
    private void bundleCalorieSwaps(DraftView.MenuView menu, Map<Long, DraftView.SlotView> slots, AllergyFilter filter,
                                    Map<Long, IngredientCandidateRow> products, List<CalorieSwap> swaps) {
        List<DraftView.ItemView> bundles = menu.items().stream()
                .filter(i -> !i.pinned() && i.kind() == DraftItemKind.PARTIAL && !i.slotIds().isEmpty()
                        && products.get(i.productId()) != null && products.get(i.productId()).getKcalPer100() != null)
                .toList();
        if (bundles.isEmpty()) {
            return;
        }
        String menuKey = MenuIngredientService.menuKey(menu.menuName());
        Map<Long, Substitute> substitutes = resultStore.findSubstitutes(menuKey, SubstitutePrompt.VERSION);
        Map<Long, MenuFitJudgement> fits = resultStore.findMenuFits(menuKey, MenuFitPrompt.VERSION);
        Function<Long, Object> fitOf = id -> fits.get(id) == null ? null : fits.get(id).fit();
        for (DraftView.ItemView item : bundles) {
            Substitute mine = substitutes.get(item.productId());
            if (mine == null) {
                continue;
            }
            Set<Long> covered = Set.copyOf(mine.coveredIngredientIds());
            List<Long> rivals = substitutes.entrySet().stream()
                    .filter(e -> e.getValue().kind() == SubstituteKind.PARTIAL
                            && Set.copyOf(e.getValue().coveredIngredientIds()).equals(covered)
                            && Objects.equals(fitOf.apply(e.getKey()), fitOf.apply(item.productId())))
                    .map(Map.Entry::getKey).toList();
            IngredientCandidateRow picked = products.get(item.productId());
            IngredientCandidateRow normal = productMapper.findCandidatesByIds(rivals).stream()
                    .filter(p -> p.isInStock() && filter.judge(p.getId(), p.getAllergy(), p.getRawMaterials()) == AllergyVerdict.ABSENT)
                    .min(java.util.Comparator.comparingInt((IngredientCandidateRow p) -> p.getName().length())
                            .thenComparing(IngredientCandidateRow::getId))
                    .orElse(null);
            if (normal == null || normal.getId().equals(item.productId())
                    || normal.getKcalPer100() != null && normal.getKcalPer100() <= picked.getKcalPer100()) {
                continue;
            }
            String ingredients = item.slotIds().stream().map(slots::get).filter(Objects::nonNull)
                    .map(DraftView.SlotView::ingredient).collect(Collectors.joining("·"));
            swaps.add(CalorieSwap.of(menu.draftMenuId(), item.slotIds().getFirst(), item.productId(), ingredients + " 묶음",
                    normal.getKcalPer100(), picked.getKcalPer100()));
        }
    }

    /**
     * 담지 못한 칸마다 이유 (저장된 판정만, LLM 없음). 재료 목록 버전이 바뀌어 칸의 재료를 모르면 이유를 모르는 것으로 (AVAILABLE).
     * 계산한 상태는 안내 문구에도 쓰도록 missingStatus 에 모은다
     */
    private List<DraftMissingSlotResponse> missingSlots(DraftView.MenuView menu, AllergyFilter filter, Map<Long, CandidateStatus> missingStatus) {
        Map<Long, Long> ingredientOfSlot = new HashMap<>();
        menu.slots().forEach(s -> {
            if (s.menuIngredientId() != null) {
                ingredientOfSlot.put(s.slotId(), s.menuIngredientId());
            }
        });
        List<DraftMissingSlotResponse> result = new ArrayList<>();
        for (Long slotId : menu.uncoveredSlotIds()) {
            IngredientCandidates status = null;
            Long menuIngredientId = ingredientOfSlot.get(slotId);
            if (menuIngredientId != null) {
                try {
                    status = candidateService.coverStatus(menuIngredientId, filter);
                } catch (GeneralException e) { // 재료 목록 버전이 바뀌어 그 재료가 없다
                    status = null;
                }
            }
            CandidateStatus candidateStatus = status == null ? CandidateStatus.AVAILABLE : status.status();
            missingStatus.put(slotId, candidateStatus);
            result.add(DraftMissingSlotResponse.of(slotId, candidateStatus, status == null ? 0 : status.unconfirmedCount()));
        }
        return result;
    }

    /**
     * 이 요리의 쓸 수 있는 완제품 (저장된 판정만, LLM 없음): 재고가 있고 알레르기가 표시로 없으며, 빼 달라고 한 재료가 들지 않은 것.
     * 맞음이 먼저, 그다음 애매. 들어 있는 재료는 대체 판정의 "대신함 + 들어 있음" 을 이 초안의 재료 이름으로 (참고용)
     */
    private List<DraftReadyMealResponse> readyMeals(DraftView.MenuView menu, String menuKey, AllergyFilter filter, boolean lowCalorie) {
        if (menu.slots().isEmpty()) {
            return List.of();
        }
        Map<Long, Substitute> readyMeals = resultStore.findSubstitutes(menuKey, SubstitutePrompt.VERSION).entrySet().stream()
                .filter(e -> e.getValue().kind() == SubstituteKind.READY_MEAL)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
        if (readyMeals.isEmpty()) {
            return List.of();
        }
        Map<Long, DraftView.SlotView> slotOfIngredient = menu.slots().stream().filter(s -> s.menuIngredientId() != null)
                .collect(Collectors.toMap(DraftView.SlotView::menuIngredientId, Function.identity(), (a, b) -> a));
        Map<Long, MenuFitJudgement> fits = resultStore.findMenuFits(menuKey, MenuFitPrompt.VERSION);
        Set<Long> inDraft = menu.items().stream().map(DraftView.ItemView::productId).collect(Collectors.toSet());
        List<DraftReadyMealResponse> result = new ArrayList<>();
        List<IngredientCandidateRow> products = productMapper.findCandidatesByIds(List.copyOf(readyMeals.keySet())).stream()
                .filter(p -> p.isInStock() && filter.judge(p.getId(), p.getAllergy(), p.getRawMaterials()) == AllergyVerdict.ABSENT)
                .sorted(java.util.Comparator.comparing((IngredientCandidateRow p) ->
                        fits.get(p.getId()) != null && fits.get(p.getId()).fit() == MenuFit.MATCH ? 0 : 1)
                        .thenComparing(IngredientCandidateRow::getId))
                .toList();
        if (lowCalorie) { // 같은 적합도 안에서 100g당 열량이 낮은 완제품 먼저 (열량이 둘 다 있을 때만)
            List<IngredientCandidateRow> reordered = new ArrayList<>();
            products.stream().collect(Collectors.groupingBy(
                            p -> fits.get(p.getId()) != null && fits.get(p.getId()).fit() == MenuFit.MATCH,
                            java.util.LinkedHashMap::new, Collectors.toList()))
                    .values().forEach(group -> reordered.addAll(
                            com.sonchae.aicart.domain.Calories.preferLower(group, IngredientCandidateRow::getKcalPer100)));
            products = reordered;
        }
        for (IngredientCandidateRow product : products) {
            Substitute substitute = readyMeals.get(product.getId());
            List<DraftView.SlotView> slots = java.util.stream.Stream.concat(
                            substitute.coveredIngredientIds().stream(), substitute.containedIngredientIds().stream())
                    .map(slotOfIngredient::get).filter(Objects::nonNull).distinct().toList();
            if (slots.stream().anyMatch(s -> s.state() == SlotState.EXCLUDED)) {
                continue; // 빼 달라고 한 재료가 든 완제품
            }
            result.add(DraftReadyMealResponse.of(product, slots.stream().map(DraftView.SlotView::ingredient).toList(),
                    inDraft.contains(product.getId())));
        }
        return result;
    }

    /** 재료 하나짜리 상품은 그 칸의 재료 적합도, 대신할 상품은 메뉴 적합 확인 + 대체 판정에서 */
    private Map<Long, ItemBasis> basisOf(DraftView.MenuView menu, String menuKey, Map<Long, MenuIngredient> ingredients) {
        if (menu.items().isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> slotOfIngredient = new HashMap<>();
        Map<Long, Long> ingredientOfSlot = new HashMap<>();
        menu.slots().stream().filter(s -> s.menuIngredientId() != null).forEach(s -> {
            slotOfIngredient.put(s.menuIngredientId(), s.slotId());
            ingredientOfSlot.put(s.slotId(), s.menuIngredientId());
        });
        boolean hasSubstitute = menu.items().stream().anyMatch(i -> i.kind() != DraftItemKind.SINGLE);
        Map<Long, MenuFitJudgement> fits = hasSubstitute ? resultStore.findMenuFits(menuKey, MenuFitPrompt.VERSION) : Map.of();
        Map<Long, Substitute> substitutes = hasSubstitute
                ? resultStore.findSubstitutes(menuKey, SubstitutePrompt.VERSION) : Map.of();

        Map<Long, ItemBasis> basis = new HashMap<>();
        for (DraftView.ItemView item : menu.items()) {
            if (item.kind() == DraftItemKind.SINGLE) {
                MenuIngredient ingredient = item.slotIds().isEmpty() ? null
                        : ingredients.get(ingredientOfSlot.get(item.slotIds().getFirst()));
                FitGrade grade = ingredient == null ? null : fitJudgementService.findGrades(ingredient).get(item.productId());
                basis.put(item.productId(), ItemBasis.of(grade == null ? null : DraftItemGrade.from(grade), null, List.of()));
                continue;
            }
            MenuFitJudgement fit = fits.get(item.productId());
            Substitute substitute = substitutes.get(item.productId());
            // 들어 있음 + 판정상 대신하지만 이 초안에선 덮지 않는 칸 (안 담은 취향 재료 등): 화면에선 둘 다 "이 상품에 들어 있음"
            List<Long> contained = substitute == null ? List.of() : java.util.stream.Stream.concat(
                            substitute.containedIngredientIds().stream(), substitute.coveredIngredientIds().stream())
                    .map(slotOfIngredient::get).filter(Objects::nonNull).filter(slot -> !item.slotIds().contains(slot))
                    .distinct().toList();
            basis.put(item.productId(), ItemBasis.of(fit == null ? null : DraftItemGrade.from(fit.fit()),
                    fit == null ? null : fit.originalDish(), contained));
        }
        return basis;
    }

    private static String criteriaOf(MenuIngredient ingredient) {
        return ingredient == null ? null : ingredient.criteria();
    }
}
