package com.sonchae.aicart.constants;

/**
 * 담긴 상품의 판정 (화면에 근거로 보인다). 재료 하나짜리 상품은 ② 재료 적합도 (대표·맞음·애매),
 * 대신할 상품은 ②' 메뉴 적합 확인 (맞음·애매) 에서 온다. 아님은 담기지 않는다.
 */
public enum DraftItemGrade {
    /** 맞음 중 이 요리에 가장 흔히 쓰는 형태 (재료 하나짜리 상품만) */
    REPRESENTATIVE,
    MATCH,
    AMBIGUOUS;

    public static DraftItemGrade from(FitGrade grade) {
        return switch (grade) {
            case REPRESENTATIVE -> REPRESENTATIVE;
            case MATCH -> MATCH;
            case AMBIGUOUS -> AMBIGUOUS;
            case NO_MATCH -> null;
        };
    }

    public static DraftItemGrade from(MenuFit fit) {
        return switch (fit) {
            case MATCH -> MATCH;
            case AMBIGUOUS -> AMBIGUOUS;
            case NO_MATCH -> null;
        };
    }
}
