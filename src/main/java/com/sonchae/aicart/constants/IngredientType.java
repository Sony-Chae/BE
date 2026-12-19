package com.sonchae.aicart.constants;

/** 재료 구분 (① 재료 뽑기가 정한다). 화면에 재료 목록의 근거로 보인다 */
public enum IngredientType {
    /** 필수: 그 요리의 기본 재료. 처음부터 담는다 */
    REQUIRED,
    /** 취향: 추가 토핑·사리처럼 취향에 따라 더 넣는 것. 처음엔 안 담는다 (① 의 optional) */
    PREFERENCE,
    /** 기본 조미료: 소금·식용유처럼 집에 흔히 있는 것. 처음엔 안 담는다 (① 의 basic) */
    BASIC_SEASONING;

    public static IngredientType of(boolean optional, boolean basic) {
        if (basic) {
            return BASIC_SEASONING;
        }
        return optional ? PREFERENCE : REQUIRED;
    }
}
