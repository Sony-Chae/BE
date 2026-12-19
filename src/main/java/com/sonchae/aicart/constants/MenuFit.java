package com.sonchae.aicart.constants;

/** 이름에 메뉴 이름이 든 상품이 사용자가 말한 메뉴인가 (ai_menu_fit). 메뉴 이름을 넓히거나 좁히지 않고 그대로의 범위로 본다. 선언 순서가 보여줄 순서다 */
public enum MenuFit {
    /** 그 메뉴다 (완제품, 이 메뉴용 양념·소스, 이 메뉴에 들어가는 재료 그 자체) */
    MATCH,
    /** 그 메뉴에 포함된다고 볼 수 있지만 완전히 같은 요리인지는 애매하다. 맞음이 없을 때만 초안에 쓴다 */
    AMBIGUOUS,
    /** 다른 요리 (형태·맛이 다름), 이름만 겹치는 상품. 대신할 상품 판정에 보내지 않는다 */
    NO_MATCH;

    public boolean onMenu() {
        return this != NO_MATCH;
    }
}
