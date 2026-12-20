package com.sonchae.aicart.domain;

/**
 * 메뉴에 완제품이 없는 이유 ("왜 이렇게 담았나요" 안내용). 저장된 대체 판정과 지금 알레르기·재고로 매 응답마다 다시 센다.
 *
 * @param cookMyself  사용자가 직접 요리로 바꿨다 (완제품 끔)
 * @param allergy     완제품에 고른 알레르기 성분이 들어 있다
 * @param unconfirmed 완제품에 알레르기 표시가 없어 확인할 수 없다
 * @param outOfStock  완제품이 품절이다
 */
public record ReadyMealAbsence(boolean cookMyself, boolean allergy, boolean unconfirmed, boolean outOfStock) {

    public static ReadyMealAbsence cookMyselfChosen() {
        return new ReadyMealAbsence(true, false, false, false);
    }

    public static ReadyMealAbsence unavailable(boolean allergy, boolean unconfirmed, boolean outOfStock) {
        return new ReadyMealAbsence(false, allergy, unconfirmed, outOfStock);
    }
}
