package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.SlotState;
import java.util.Set;

/**
 * 초안에 적용할 변경 하나. 대화 이해(LLM)나 화면 버튼이 이 목록으로 바꾸고, 서버가 적용한 뒤 다시 계산한다.
 */
public sealed interface DraftChange {

    /** 칸 상태 바꾸기: AUTO / DIY / HOME / OFF. 고정은 {@link Pin} 으로 */
    record SetSlotState(Long slotId, SlotState state) implements DraftChange {
    }

    /** 예전 초안용: 자동으로 담긴 완제품을 재료로 다시 꾸린다 (false). 지금은 완제품을 자동으로 담지 않는다 */
    record SetReadyMealAllowed(Long draftMenuId, boolean allowed) implements DraftChange {
    }

    /**
     * 이 칸을 이 상품으로 고정. 일부 상품이면 그 상품이 덮는 칸이 모두 고정된다.
     * confirmUnlabeled: 알레르기 표시가 없는 상품을 사용자가 직접 확인하고 고름 ([재료 직접 고르기])
     */
    record Pin(Long slotId, Long productId, boolean confirmUnlabeled) implements DraftChange {
    }

    /** 이 칸을 덮는 고정 상품을 풀고 그 칸들을 AUTO 로 */
    record Unpin(Long slotId) implements DraftChange {
    }

    /** 담긴 상품을 뺀다. 그 상품만 덮던 칸은 안 담음이 된다 (다른 상품으로 다시 채우지 않는다) */
    record RemoveItem(Long productId) implements DraftChange {
    }

    /** 완제품을 재료와 따로 더 담는다 (재료 구성은 그대로). 이 메뉴의 쓸 수 있는 완제품이어야 한다 */
    record AddReadyMeal(Long draftMenuId, Long productId) implements DraftChange {
    }

    /** 이 메뉴를 처음 추천으로 되돌린다: 고정을 모두 풀고, 칸 상태를 처음 값으로, 완제품 켜기. 알레르기는 그대로 */
    record ResetMenu(Long draftMenuId) implements DraftChange {
    }

    /** 이 대화의 알레르기를 통째로 바꾼다 */
    record SetAllergies(Set<Long> allergenIds) implements DraftChange {
    }

    /** 열량 낮게 (다이어트 중) 켜기·끄기. 바뀌면 직접 고른 상품·칸 상태는 두고 나머지를 다시 고른다 */
    record SetLowCalorie(boolean lowCalorie) implements DraftChange {
    }

    /**
     * 이 메뉴에 재료 칸을 하나 더한다 — 요리의 재료 목록에 없는 재료를 사용자가 넣어 달라고 했을 때.
     * 서버가 그 재료의 상품을 찾아 담고, 없으면 빠진 재료로 둔다. 같은 이름의 칸이 이미 있으면 아무것도 하지 않는다
     */
    record AddIngredient(Long draftMenuId, String ingredient) implements DraftChange {
    }

    static DraftChange addIngredient(Long draftMenuId, String ingredient) {
        return new AddIngredient(draftMenuId, ingredient);
    }

    static DraftChange setLowCalorie(boolean lowCalorie) {
        return new SetLowCalorie(lowCalorie);
    }

    static DraftChange setSlotState(Long slotId, SlotState state) {
        return new SetSlotState(slotId, state);
    }

    static DraftChange setReadyMealAllowed(Long draftMenuId, boolean allowed) {
        return new SetReadyMealAllowed(draftMenuId, allowed);
    }

    static DraftChange pin(Long slotId, Long productId) {
        return new Pin(slotId, productId, false);
    }

    static DraftChange pinConfirmed(Long slotId, Long productId) {
        return new Pin(slotId, productId, true);
    }

    static DraftChange unpin(Long slotId) {
        return new Unpin(slotId);
    }

    static DraftChange removeItem(Long productId) {
        return new RemoveItem(productId);
    }

    static DraftChange addReadyMeal(Long draftMenuId, Long productId) {
        return new AddReadyMeal(draftMenuId, productId);
    }

    static DraftChange resetMenu(Long draftMenuId) {
        return new ResetMenu(draftMenuId);
    }

    static DraftChange setAllergies(Set<Long> allergenIds) {
        return new SetAllergies(Set.copyOf(allergenIds));
    }
}
