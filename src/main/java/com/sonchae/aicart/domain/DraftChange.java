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

    /** "직접 할거야" 면 false (완제품을 쓰지 않는다) */
    record SetReadyMealAllowed(Long draftMenuId, boolean allowed) implements DraftChange {
    }

    /** 이 칸을 이 상품으로 고정. 일부 상품이면 그 상품이 덮는 칸이 모두 고정된다 */
    record Pin(Long slotId, Long productId) implements DraftChange {
    }

    /** 이 칸을 덮는 고정 상품을 풀고 그 칸들을 AUTO 로 */
    record Unpin(Long slotId) implements DraftChange {
    }

    /** 이 대화의 알레르기를 통째로 바꾼다 */
    record SetAllergies(Set<Long> allergenIds) implements DraftChange {
    }

    static DraftChange setSlotState(Long slotId, SlotState state) {
        return new SetSlotState(slotId, state);
    }

    static DraftChange setReadyMealAllowed(Long draftMenuId, boolean allowed) {
        return new SetReadyMealAllowed(draftMenuId, allowed);
    }

    static DraftChange pin(Long slotId, Long productId) {
        return new Pin(slotId, productId);
    }

    static DraftChange unpin(Long slotId) {
        return new Unpin(slotId);
    }

    static DraftChange setAllergies(Set<Long> allergenIds) {
        return new SetAllergies(Set.copyOf(allergenIds));
    }
}
