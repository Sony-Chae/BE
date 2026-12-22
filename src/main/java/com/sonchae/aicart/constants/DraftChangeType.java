package com.sonchae.aicart.constants;

/** 초안 변경 요청 종류 ({@link com.sonchae.aicart.domain.DraftChange} 와 하나씩 맞는다) */
public enum DraftChangeType {
    /** 칸 상태: slotId + state (AUTO / DIY / HOME / OFF) */
    SET_SLOT_STATE,
    /** 완제품 쓰기: draftMenuId + allowed ("직접 요리로" 면 false) */
    SET_READY_MEAL_ALLOWED,
    /** 상품 고정: slotId + productId */
    PIN,
    /** 고정 풀기: slotId */
    UNPIN,
    /** 상품 빼기: productId. 그 상품만 덮던 칸은 안 담음 */
    REMOVE_ITEM,
    /** 완제품 더 담기: draftMenuId + productId. 재료는 그대로 두고 완제품만 추가 */
    ADD_READY_MEAL,
    /** 처음 추천으로 되돌리기: draftMenuId */
    RESET_MENU,
    /** 이 대화의 알레르기 통째로 바꾸기: allergenIds */
    SET_ALLERGIES,
    /** 열량 낮게 (다이어트 중) 켜기·끄기: lowCalorie */
    SET_LOW_CALORIE,
    /** 재료 칸 더하기: draftMenuId + ingredient (요리의 재료 목록에 없는 재료) */
    ADD_INGREDIENT
}
