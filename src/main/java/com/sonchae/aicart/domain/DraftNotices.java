package com.sonchae.aicart.domain;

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

    private DraftNotices() {
    }

    /**
     * @param basis        메뉴 id → 상품 id → 근거
     * @param removedNames 이번 변경에서 알레르기·품절로 뺀 고정 상품 이름
     */
    public static List<DraftNotice> build(DraftView view, Map<Long, Map<Long, ItemBasis>> basis, List<String> removedNames) {
        List<DraftNotice> notices = new ArrayList<>();
        removedNames.forEach(name -> notices.add(DraftNotice.of(DraftNoticeType.REMOVED_PINNED, null, List.of(), null,
                Josa.eunNeun(name) + " 알레르기나 품절로 장바구니에서 뺐어요.")));
        if (view.status() != DraftStatus.DRAFTING) {
            return notices;
        }
        for (DraftView.MenuView menu : view.menus()) {
            notices.addAll(ofMenu(menu, basis.getOrDefault(menu.draftMenuId(), Map.of())));
        }
        return notices;
    }

    private static List<DraftNotice> ofMenu(DraftView.MenuView menu, Map<Long, ItemBasis> basis) {
        List<DraftNotice> notices = new ArrayList<>();
        Map<Long, DraftView.SlotView> slots = menu.slots().stream()
                .collect(Collectors.toMap(DraftView.SlotView::slotId, s -> s));

        if (!menu.uncoveredSlotIds().isEmpty()) {
            notices.add(DraftNotice.of(DraftNoticeType.MISSING_INGREDIENT, menu.draftMenuId(), menu.uncoveredSlotIds(), null,
                    Josa.eunNeun(names(menu.uncoveredSlotIds(), slots)) + " 맞는 상품을 찾지 못했어요."));
        }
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
                notices.add(DraftNotice.of(DraftNoticeType.READY_MEAL, menu.draftMenuId(), item.slotIds(), item.productId(),
                        Josa.eunNeun(menu.menuName()) + " 완제품 " + item.name()
                                + " 하나로 담았어요. 직접 만들고 싶으면 직접 요리로 바꿀 수 있어요."));
            }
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
                notices.add(DraftNotice.of(DraftNoticeType.CONTAINED, menu.draftMenuId(), contained, item.productId(),
                        Josa.eunNeun(names(contained, slots)) + " " + item.name() + "에 들어 있어서 빼도 돼요."));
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
