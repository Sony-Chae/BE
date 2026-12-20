package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.domain.SlotCover.Option;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 칸 채우기 입력 만들기: 초안 칸의 사용자 조건 + 쓸 수 있는 상품 → {@link SlotCover} 의 덮을 칸·고정·후보.
 * <p>
 * 넘겨받는 상품은 이미 걸러진 것이다 (재고·알레르기: 대신할 상품은 {@code SubstituteService}, 단일 재료의 추천 상품은
 * {@code IngredientCandidateService} 가 거른다). 여기서는 칸 조건만 적용한다.
 * <ul>
 *   <li>덮을 칸: AUTO·DIY. HOME·OFF 는 빼고, PINNED 는 고정한 상품이 덮는다. PINNED 칸도 칸 목록에는 넣는다 — 이미 덮인 칸이라
 *       다시 덮지 않지만, 후보가 고정 칸과 겹치는지 세려면 그 칸이 보여야 한다 ({@link SlotCover} 의 겹친 칸 수)</li>
 *   <li>완제품: "직접 할거야"(readyMealAllowed = false) 면 뺀다</li>
 *   <li>완제품·일부: DIY 칸을 하나라도 품으면 뺀다 (그 칸은 단일 재료로만)</li>
 *   <li>단일: 덮을 칸마다 추천 상품 하나. 같은 상품이 여러 칸의 기본이면 한 후보로 합친다. 없으면 그 칸은 "없음"</li>
 *   <li>후보 순서 (같은 상품 수일 때 앞선 쪽): 완제품 → 일부 (넘겨받은 순서) → 단일 (칸 순서)</li>
 * </ul>
 * 판정의 칸 id (ai_menu_ingredient.id) 는 초안 칸 id 로 바꾼다. 초안에 없는 판정 칸은 무시한다 (프롬프트 버전이 바뀐 경우).
 */
public final class CoverCandidates {

    private final List<Long> slotIds;
    private final List<Option> fixed;
    private final List<Option> options;
    private final Map<Long, DraftItemKind> kinds;

    private CoverCandidates(List<Long> slotIds, List<Option> fixed, List<Option> options, Map<Long, DraftItemKind> kinds) {
        this.slotIds = List.copyOf(slotIds);
        this.fixed = List.copyOf(fixed);
        this.options = List.copyOf(options);
        this.kinds = Map.copyOf(kinds);
    }

    /**
     * @param slots                 초안 칸 (화면 순서)
     * @param readyMealAllowed      false 면 완제품을 쓰지 않는다 ("직접 할거야")
     * @param pinned                사용자가 고정한 상품
     * @param substitutes           쓸 수 있는 완제품·일부 (덮는 칸은 판정 칸 id). NONE 은 무시한다
     * @param defaultSingles        판정 칸 id → 그 칸의 기본 단일 상품 id (쓸 수 있는 것만)
     */
    public static CoverCandidates build(List<DraftSlot> slots, boolean readyMealAllowed, List<PinnedItem> pinned,
                                        List<SubstituteProduct> substitutes, Map<Long, Long> defaultSingles) {
        Map<Long, Long> slotOfIngredient = new HashMap<>();
        List<Long> toCover = new ArrayList<>();
        Set<Long> diy = new LinkedHashSet<>();
        for (DraftSlot slot : slots) {
            if (slot.menuIngredientId() != null) {
                slotOfIngredient.put(slot.menuIngredientId(), slot.id());
            }
            if (slot.state().toCover() || slot.state() == SlotState.PINNED) {
                toCover.add(slot.id());
            }
            if (slot.state() == SlotState.DIY) {
                diy.add(slot.id());
            }
        }

        Map<Long, DraftItemKind> kinds = new HashMap<>();
        substitutes.forEach(s -> {
            if (s.kind() != SubstituteKind.NONE) {
                kinds.put(s.productId(), s.kind() == SubstituteKind.READY_MEAL ? DraftItemKind.READY_MEAL : DraftItemKind.PARTIAL);
            }
        });
        Set<Long> pinnedIds = pinned.stream().map(PinnedItem::productId).collect(Collectors.toSet());
        List<Option> fixed = pinned.stream().map(p -> Option.of(p.productId(), p.slotIds(), 0)).toList();
        pinned.forEach(p -> kinds.putIfAbsent(p.productId(), DraftItemKind.SINGLE));

        List<Option> options = new ArrayList<>();
        for (SubstituteKind kind : List.of(SubstituteKind.READY_MEAL, SubstituteKind.PARTIAL)) {
            if (kind == SubstituteKind.READY_MEAL && !readyMealAllowed) {
                continue;
            }
            for (SubstituteProduct substitute : substitutes) {
                if (substitute.kind() != kind || pinnedIds.contains(substitute.productId())) {
                    continue;
                }
                Set<Long> covers = substitute.coveredIngredientIds().stream()
                        .map(slotOfIngredient::get)
                        .filter(id -> id != null)
                        .collect(Collectors.toCollection(LinkedHashSet::new));
                if (!covers.isEmpty() && covers.stream().noneMatch(diy::contains)) {
                    options.add(Option.of(substitute.productId(), covers, 0));
                }
            }
        }

        Map<Long, Set<Long>> singleCovers = new LinkedHashMap<>();
        for (DraftSlot slot : slots) {
            Long product = slot.state().toCover() && slot.menuIngredientId() != null
                    ? defaultSingles.get(slot.menuIngredientId()) : null;
            if (product != null && !pinnedIds.contains(product)) {
                singleCovers.computeIfAbsent(product, k -> new LinkedHashSet<>()).add(slot.id());
            }
        }
        singleCovers.forEach((product, covers) -> {
            options.add(Option.of(product, covers, 0));
            kinds.putIfAbsent(product, DraftItemKind.SINGLE);
        });
        return new CoverCandidates(toCover, fixed, options, kinds);
    }

    public SlotCover.Result solve() {
        return SlotCover.solve(slotIds, fixed, options);
    }

    /** 덮을 초안 칸 (화면 순서) */
    public List<Long> slotIds() {
        return slotIds;
    }

    public List<Option> fixed() {
        return fixed;
    }

    /** 고를 후보 (선호 순서) */
    public List<Option> options() {
        return options;
    }

    /** 결과 상품을 초안에 저장할 때의 종류. 모르는 상품이면 null */
    public DraftItemKind kindOf(Long productId) {
        return kinds.get(productId);
    }
}
