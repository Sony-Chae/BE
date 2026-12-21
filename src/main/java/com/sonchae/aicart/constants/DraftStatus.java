package com.sonchae.aicart.constants;

/** 초안 상태 (ai_cart_draft.status) */
public enum DraftStatus {
    /** 처음 계산 중. 처음 보는 메뉴면 재료 뽑기·판정 (LLM) 때문에 백그라운드에서 끝나고 알림이 간다 */
    PREPARING,
    /** 작성 중. 보고 바꿀 수 있다 */
    DRAFTING,
    /** 처음 계산에 실패했다 (LLM 응답 없음, 재료를 못 찾음 등). 새로 만들어야 한다 */
    FAILED,
    /** 장바구니에 담았다. 담은 뒤에도 고칠 수 있고 (고치면 작성 중으로 돌아간다) 다시 담을 수 있다 (2026-12-21) */
    COMMITTED,
    /** 버려졌다 */
    ABANDONED;

    /** 보고 바꾸고 담을 수 있는 상태 (작성 중 · 담은 뒤) */
    public boolean editable() {
        return this == DRAFTING || this == COMMITTED;
    }
}
