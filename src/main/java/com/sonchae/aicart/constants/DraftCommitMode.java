package com.sonchae.aicart.constants;

/** 초안을 담을 때, 장바구니에 같은 요리로 담아 둔 상품이 있으면 어떻게 할지 */
public enum DraftCommitMode {
    /** 그대로 두고 더 담는다 (이미 있는 상품은 수량을 더하지 않고 초안 수량까지만 올린다) */
    ADD,
    /** 같은 요리로 담아 둔 상품을 빼고 이 초안으로 바꾼다 (다른 요리도 쓰는 상품은 남긴다) */
    REPLACE
}
