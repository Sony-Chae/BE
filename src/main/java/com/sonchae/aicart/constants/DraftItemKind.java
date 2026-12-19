package com.sonchae.aicart.constants;

/** 초안에 담긴 상품이 칸을 덮는 방식 (ai_cart_draft_item.kind) */
public enum DraftItemKind {
    /** 완제품: 칸 전부 */
    READY_MEAL,
    /** 일부: 양념·재료 묶음, 칸 여러 개 */
    PARTIAL,
    /** 단일 재료: 칸 하나 (같은 상품이 기본인 칸이 여럿이면 그 칸들) */
    SINGLE
}
