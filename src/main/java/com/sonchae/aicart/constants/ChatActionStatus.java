package com.sonchae.aicart.constants;

/** 대화 동작 하나를 어떻게 처리했는지. 화면은 이 값으로 답 문장을 만든다 */
public enum ChatActionStatus {
    /** 장바구니에 적용했다 */
    APPLIED,
    /** 적용하지 않고 물어본다 (확인하면 pendingChanges 를 PATCH) */
    PROPOSED,
    /** 이미 그렇게 돼 있어 바꿀 게 없다 (완제품이 이미 담김, 이미 뺀 재료 등) */
    UNCHANGED,
    /** 대상을 지금 장바구니에서 찾지 못했다 */
    NOT_FOUND,
    /** 넣어 달라고 한 재료의 칸은 더했지만 담을 상품이 없다 (빠진 재료에 이유와 함께 보인다) */
    NO_PRODUCT,
    /** 장바구니를 바꾸지 않는 동작 (다른 상품 보기, 다른 요리, 할 수 없는 요청) */
    INFO
}
