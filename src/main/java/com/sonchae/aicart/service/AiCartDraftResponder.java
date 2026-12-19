package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.DraftItemGrade;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.controller.dto.response.DraftIngredientResponse;
import com.sonchae.aicart.controller.dto.response.DraftItemResponse;
import com.sonchae.aicart.controller.dto.response.DraftMenuResponse;
import com.sonchae.aicart.controller.dto.response.DraftNoticeResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.domain.DraftNotices;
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

    public DraftResponse respond(DraftView view, List<Long> removedPinnedProductIds) {
        Set<Long> productIds = new LinkedHashSet<>(removedPinnedProductIds);
        view.menus().forEach(m -> m.items().forEach(i -> productIds.add(i.productId())));
        Map<Long, IngredientCandidateRow> products = productIds.isEmpty() ? Map.of()
                : productMapper.findCandidatesByIds(List.copyOf(productIds)).stream()
                        .collect(Collectors.toMap(IngredientCandidateRow::getId, Function.identity(), (a, b) -> a));

        Map<Long, Map<Long, ItemBasis>> basis = new HashMap<>();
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
                    menu.uncoveredSlotIds()));
        }
        List<String> removedNames = removedPinnedProductIds.stream()
                .map(id -> products.containsKey(id) ? products.get(id).getName() : "고정한 상품")
                .toList();
        List<DraftNoticeResponse> notices = DraftNotices.build(view, basis, removedNames).stream()
                .map(DraftNoticeResponse::from).toList();
        return DraftResponse.of(view.draftId(), view.status(), view.version(), view.allergenIds(), menus, notices,
                removedPinnedProductIds);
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
