package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import java.util.List;
import java.util.Set;

/**
 * 초안을 보여주는 모양 (화면·대화 설명이 읽는다).
 *
 * @param status  준비 중이면 메뉴 이름만 있고 칸·상품은 비어 있다
 * @param version 다음 변경 때 보낼 버전
 */
public record DraftView(Long draftId, DraftStatus status, long version, Set<Long> allergenIds, boolean lowCalorie,
                        List<MenuView> menus) {

    public static DraftView of(Long draftId, DraftStatus status, long version, Set<Long> allergenIds, boolean lowCalorie,
                               List<MenuView> menus) {
        return new DraftView(draftId, status, version, Set.copyOf(allergenIds), lowCalorie, List.copyOf(menus));
    }

    /** @param uncoveredSlotIds 덮어야 하는데 쓸 수 있는 상품이 없는 칸 ("없음") */
    public record MenuView(Long draftMenuId, String menuName, boolean readyMealAllowed, List<SlotView> slots,
                           List<ItemView> items, List<Long> uncoveredSlotIds) {

        public static MenuView of(Long draftMenuId, String menuName, boolean readyMealAllowed, List<SlotView> slots,
                                  List<ItemView> items, List<Long> uncoveredSlotIds) {
            return new MenuView(draftMenuId, menuName, readyMealAllowed, List.copyOf(slots), List.copyOf(items),
                    List.copyOf(uncoveredSlotIds));
        }
    }

    /** @param optional 취향 재료, basic 기본 조미료 */
    public record SlotView(Long slotId, Long menuIngredientId, String ingredient, boolean optional, boolean basic, SlotState state) {

        public static SlotView of(Long slotId, Long menuIngredientId, String ingredient, boolean optional, boolean basic,
                                  SlotState state) {
            return new SlotView(slotId, menuIngredientId, ingredient, optional, basic, state);
        }
    }

    public record ItemView(Long productId, String name, DraftItemKind kind, boolean pinned, int quantity, List<Long> slotIds) {

        public static ItemView of(Long productId, String name, DraftItemKind kind, boolean pinned, int quantity,
                                  List<Long> slotIds) {
            return new ItemView(productId, name, kind, pinned, quantity, List.copyOf(slotIds));
        }
    }
}
