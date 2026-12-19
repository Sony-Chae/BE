package com.sonchae.aicart.constants;

/** 초안 상품이 장바구니에 이미 있을 때 */
public enum CartMergePolicy {
    /** 장바구니 수량에 초안 수량을 더한다 */
    ADD,
    /** 장바구니 수량을 초안 수량으로 바꾼다 */
    REPLACE
}
