package com.sonchae.aicart.constants;

/** 이름에 메뉴 이름이 든 상품이 그 요리의 재료를 대신하는 정도 (ai_substitute). 선언 순서가 보여줄 순서다 */
public enum SubstituteKind {
    /** 데우거나 끓이기만 하면 되는 완제품. 취향 재료를 뺀 칸 전부를 대신한다 */
    READY_MEAL,
    /** 양념·소스·반조리. 재료 칸 2개 이상을 대신한다 (된장찌개양념 → 된장·마늘) */
    PARTIAL,
    /** 대신하지 않는다 (재료 하나 그 자체, 이름만 겹치는 상품). "이미 물어본 상품" 표시로만 쓴다 */
    NONE
}
