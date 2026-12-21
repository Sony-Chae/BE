package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 초안 하나를 메모리에 읽어 둔 것. 변경을 적용하고 (칸 상태·고정·알레르기), 칸 채우기 결과로 담긴 상품을 바꾼 뒤 통째로 저장한다.
 * 저장은 읽을 때의 버전으로 확인한다 (그 사이에 다른 요청이 바꿨으면 충돌).
 */
public final class Draft {

    private final Long id;
    private final Long userId;
    private final DraftStatus status;
    private final long version;
    private Set<Long> allergenIds;
    /** 알레르기 표시가 없지만 사용자가 직접 확인하고 고른 상품 (이 대화의 알레르기를 바꾸면 비운다) */
    private Set<Long> confirmedProductIds;
    /** 열량 낮게 (다이어트 중): 같은 재료의 상품 중 100g당 열량 표시가 낮은 쪽을 고른다 */
    private boolean lowCalorie;
    private final List<Menu> menus;

    private Draft(Long id, Long userId, DraftStatus status, long version, Set<Long> allergenIds, Set<Long> confirmedProductIds,
                  List<Menu> menus) {
        this.id = id;
        this.userId = userId;
        this.status = status;
        this.version = version;
        this.allergenIds = Set.copyOf(allergenIds);
        this.confirmedProductIds = Set.copyOf(confirmedProductIds);
        this.menus = List.copyOf(menus);
    }

    public static Draft of(Long id, Long userId, DraftStatus status, long version, Set<Long> allergenIds, List<Menu> menus) {
        return of(id, userId, status, version, allergenIds, Set.of(), menus);
    }

    public static Draft of(Long id, Long userId, DraftStatus status, long version, Set<Long> allergenIds, Set<Long> confirmedProductIds,
                           List<Menu> menus) {
        return new Draft(id, userId, status, version, allergenIds, confirmedProductIds, menus);
    }

    public DraftStatus status() {
        return status;
    }

    public Long id() {
        return id;
    }

    public Long userId() {
        return userId;
    }

    /** 읽을 때의 버전 */
    public long version() {
        return version;
    }

    public Set<Long> allergenIds() {
        return allergenIds;
    }

    public List<Menu> menus() {
        return menus;
    }

    /** 알레르기가 바뀌면 직접 확인한 상품도 비운다 (그때의 알레르기 기준으로 확인한 것이라) */
    public void setAllergenIds(Set<Long> allergenIds) {
        if (!this.allergenIds.equals(Set.copyOf(allergenIds))) {
            this.confirmedProductIds = Set.of();
        }
        this.allergenIds = Set.copyOf(allergenIds);
    }

    public boolean lowCalorie() {
        return lowCalorie;
    }

    public void setLowCalorie(boolean lowCalorie) {
        this.lowCalorie = lowCalorie;
    }

    public Set<Long> confirmedProductIds() {
        return confirmedProductIds;
    }

    /** 알레르기 표시가 없는 상품을 사용자가 직접 확인했다 */
    public void confirmProduct(Long productId) {
        Set<Long> next = new java.util.HashSet<>(confirmedProductIds);
        next.add(productId);
        this.confirmedProductIds = Set.copyOf(next);
    }

    public Menu menu(Long draftMenuId) {
        return menus.stream().filter(m -> m.id.equals(draftMenuId)).findFirst()
                .orElseThrow(() -> new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE));
    }

    public Menu menuOfItem(Long productId) {
        return menus.stream().filter(m -> m.items.stream().anyMatch(i -> i.productId().equals(productId))).findFirst()
                .orElseThrow(() -> new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE));
    }

    public Menu menuOfSlot(Long slotId) {
        return menus.stream().filter(m -> m.findSlot(slotId) != null).findFirst()
                .orElseThrow(() -> new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE));
    }

    /** 초안 안의 메뉴 하나와 그 칸·담긴 상품 */
    public static final class Menu {

        private final Long id;
        private final String menuKey;
        private final String menuName;
        private boolean readyMealAllowed;
        private final List<Slot> slots;
        private final List<DraftItem> items;

        private Menu(Long id, String menuKey, String menuName, boolean readyMealAllowed, List<Slot> slots, List<DraftItem> items) {
            this.id = id;
            this.menuKey = menuKey;
            this.menuName = menuName;
            this.readyMealAllowed = readyMealAllowed;
            this.slots = List.copyOf(slots);
            this.items = new ArrayList<>(items);
        }

        public static Menu of(Long id, String menuKey, String menuName, boolean readyMealAllowed, List<Slot> slots,
                              List<DraftItem> items) {
            return new Menu(id, menuKey, menuName, readyMealAllowed, slots, items);
        }

        public Long id() {
            return id;
        }

        public String menuKey() {
            return menuKey;
        }

        public String menuName() {
            return menuName;
        }

        public boolean readyMealAllowed() {
            return readyMealAllowed;
        }

        public List<Slot> slots() {
            return slots;
        }

        public List<DraftItem> items() {
            return List.copyOf(items);
        }

        public List<DraftItem> pinnedItems() {
            return items.stream().filter(DraftItem::pinned).toList();
        }

        public void setReadyMealAllowed(boolean allowed) {
            this.readyMealAllowed = allowed;
        }

        public Slot slot(Long slotId) {
            Slot slot = findSlot(slotId);
            if (slot == null) {
                throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
            }
            return slot;
        }

        private Slot findSlot(Long slotId) {
            return slots.stream().filter(s -> s.id.equals(slotId)).findFirst().orElse(null);
        }

        /** 칸 상태 바꾸기. 고정이던 칸이면 고정을 먼저 푼다 */
        public void setSlotState(Long slotId, SlotState state) {
            if (state == SlotState.PINNED) {
                throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
            }
            Slot slot = slot(slotId);
            if (slot.state == SlotState.PINNED) {
                unpin(slotId);
            }
            slot.state = state;
        }

        /** 상품을 고정한다. 덮을 칸 중 이미 고정된 칸이 있으면 그 고정을 먼저 푼다 */
        public void pin(Long productId, DraftItemKind kind, Collection<Long> slotIds) {
            for (Long slotId : slotIds) {
                if (slot(slotId).state == SlotState.PINNED) {
                    unpin(slotId);
                }
            }
            items.removeIf(i -> i.productId().equals(productId));
            items.add(DraftItem.of(productId, kind, true, 1, List.copyOf(new LinkedHashSet<>(slotIds))));
            slotIds.forEach(s -> slot(s).state = SlotState.PINNED);
        }

        /** 이 칸을 덮는 고정 상품을 풀고, 그 상품이 덮던 고정 칸을 AUTO 로 */
        public void unpin(Long slotId) {
            slot(slotId);
            items.stream().filter(i -> i.pinned() && i.slotIds().contains(slotId)).findFirst()
                    .ifPresent(i -> dropPinned(i.productId()));
        }

        /** 고정 상품을 뺀다 (알레르기·품절). 그 칸들은 AUTO 로 */
        public void dropPinned(Long productId) {
            DraftItem item = items.stream().filter(i -> i.pinned() && i.productId().equals(productId)).findFirst().orElse(null);
            if (item == null) {
                return;
            }
            items.remove(item);
            item.slotIds().forEach(s -> {
                Slot slot = slot(s);
                if (slot.state == SlotState.PINNED) {
                    slot.state = SlotState.AUTO;
                }
            });
        }

        /**
         * 이 칸을 덮는 계산된 상품 (고정 안 한 것) 을 뺀다. 그 칸의 상품을 다른 상품으로 바꿀 때 (고정 전에) 부른다.
         * 바꾼 상품이 덮지 않는 칸은 비게 되어 다음 칸 채우기가 채운다.
         */
        public void dropComputedCovering(Long slotId) {
            slot(slotId);
            items.removeIf(i -> !i.pinned() && i.slotIds().contains(slotId));
        }

        /** 담긴 상품을 뺀다. 남은 상품 중 아무것도 덮지 않게 된 칸은 안 담음, 고정이던 칸이 다른 상품으로 덮여 있으면 자동 */
        public void removeItem(Long productId) {
            DraftItem item = items.stream().filter(i -> i.productId().equals(productId)).findFirst()
                    .orElseThrow(() -> new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE));
            items.remove(item);
            for (Long slotId : item.slotIds()) {
                Slot slot = slot(slotId);
                boolean stillCovered = items.stream().anyMatch(i -> i.slotIds().contains(slotId));
                if (!stillCovered) {
                    if (slot.state != SlotState.EXCLUDED) {
                        slot.state = SlotState.OFF;
                    }
                } else if (slot.state == SlotState.PINNED && items.stream().noneMatch(i -> i.pinned() && i.slotIds().contains(slotId))) {
                    slot.state = SlotState.AUTO;
                }
            }
        }

        /**
         * 완제품을 재료와 따로 더 담는다. 칸을 덮지 않는다 — 재료 구성은 그대로 두고 상품만 는다 (2026-12-21).
         * 겹치는 재료를 뺄지는 사용자가 정한다. 이미 담긴 상품이면 400
         */
        public void addReadyMeal(Long productId) {
            if (items.stream().anyMatch(i -> i.productId().equals(productId))) {
                throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
            }
            items.add(DraftItem.of(productId, DraftItemKind.READY_MEAL, true, 1, List.of()));
        }

        /** 이 칸들 중 어떤 상품도 덮지 않는 자동·직접 칸을 안 담음으로 (바꾸기로 빠진 재료. 다음 칸 채우기가 채우지 않게) */
        public void offIfUncovered(Collection<Long> slotIds) {
            for (Long slotId : slotIds) {
                Slot slot = slot(slotId);
                boolean covered = items.stream().anyMatch(i -> i.slotIds().contains(slotId));
                if (!covered && slot.state.toCover()) {
                    slot.state = SlotState.OFF;
                }
            }
        }

        /** 처음 추천 상태로: 담긴 상품을 모두 빼고 (고정 포함), 칸 상태는 처음 값 (취향·기본 조미료는 안 담음, 나머지는 자동), 완제품 켜기 */
        public void reset() {
            items.clear();
            slots.forEach(s -> s.state = s.optional || s.basic ? SlotState.OFF : SlotState.AUTO);
            readyMealAllowed = true;
        }

        /** 칸 채우기 결과로 바꾼다. 고정 상품은 그대로 둔다 */
        public void replaceComputed(List<DraftItem> computed) {
            items.removeIf(i -> !i.pinned());
            items.addAll(computed);
        }

        /** 덮어야 하는데 (자동·직접·고정) 어떤 상품도 덮지 않는 칸 */
        public List<Long> uncoveredSlotIds() {
            Set<Long> covered = new HashSet<>();
            items.forEach(i -> covered.addAll(i.slotIds()));
            return slots.stream()
                    .filter(s -> (s.state.toCover() || s.state == SlotState.PINNED) && !covered.contains(s.id))
                    .map(s -> s.id)
                    .toList();
        }

        public DraftView.MenuView view(Map<Long, String> productNames) {
            List<DraftView.SlotView> slotViews = slots.stream()
                    .map(s -> DraftView.SlotView.of(s.id, s.menuIngredientId, s.ingredient, s.optional, s.basic, s.state)).toList();
            List<DraftView.ItemView> itemViews = items.stream()
                    .map(i -> DraftView.ItemView.of(i.productId(), productNames.get(i.productId()), i.kind(), i.pinned(),
                            i.quantity(), i.slotIds()))
                    .toList();
            return DraftView.MenuView.of(id, menuName, readyMealAllowed, slotViews, itemViews, uncoveredSlotIds());
        }
    }

    /** 초안 칸 (재료 칸을 복사해 든다) */
    public static final class Slot {

        private final Long id;
        private final Long menuIngredientId;
        private final String ingredient;
        private final int seq;
        private final boolean optional;
        private final boolean basic;
        private SlotState state;

        private Slot(Long id, Long menuIngredientId, String ingredient, int seq, boolean optional, boolean basic, SlotState state) {
            this.id = id;
            this.menuIngredientId = menuIngredientId;
            this.ingredient = ingredient;
            this.seq = seq;
            this.optional = optional;
            this.basic = basic;
            this.state = state;
        }

        /** @param optional 취향 재료, basic 기본 조미료 (① 이 정함, 초안에 복사) */
        public static Slot of(Long id, Long menuIngredientId, String ingredient, int seq, boolean optional, boolean basic,
                              SlotState state) {
            return new Slot(id, menuIngredientId, ingredient, seq, optional, basic, state);
        }

        public Long id() {
            return id;
        }

        public Long menuIngredientId() {
            return menuIngredientId;
        }

        public String ingredient() {
            return ingredient;
        }

        public int seq() {
            return seq;
        }

        public boolean optional() {
            return optional;
        }

        public boolean basic() {
            return basic;
        }

        public SlotState state() {
            return state;
        }

        public DraftSlot toDraftSlot() {
            return DraftSlot.of(id, menuIngredientId, state);
        }
    }
}
