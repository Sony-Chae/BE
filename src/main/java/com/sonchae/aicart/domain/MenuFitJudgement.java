package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.MenuFit;

/**
 * 메뉴 적합 확인 한 건 (ai_menu_fit 한 줄의 판정 부분).
 *
 * @param originalDish 상품이 원래 무슨 요리용인지 (LLM 이 판정하며 먼저 적는다, "인도 마크니 카레"). 안 적었으면 null
 */
public record MenuFitJudgement(MenuFit fit, String originalDish) {

    public static MenuFitJudgement of(MenuFit fit, String originalDish) {
        return new MenuFitJudgement(fit, originalDish);
    }

    public static MenuFitJudgement of(MenuFit fit) {
        return new MenuFitJudgement(fit, null);
    }
}
