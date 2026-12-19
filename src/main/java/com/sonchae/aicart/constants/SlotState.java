package com.sonchae.aicart.constants;

/** 초안 칸의 사용자 조건 (ai_cart_draft_slot.state) */
public enum SlotState {
    /** 서버가 칸 채우기로 덮는다 (완제품·일부·단일 무엇이든) */
    AUTO,
    /** 직접 만든다: 단일 재료로만 덮는다 (이 칸을 품은 완제품·일부는 못 쓴다) */
    DIY,
    /** 사용자가 고른 상품으로 고정. 다시 계산해도 바뀌지 않는다 */
    PINNED,
    /** 집에 있음 */
    HOME,
    /** 안 담음. 취향 재료·기본 조미료의 처음 상태, "빼줘" */
    OFF;

    /** 칸 채우기가 덮어야 하는 칸 */
    public boolean toCover() {
        return this == AUTO || this == DIY;
    }
}
