package com.sonchae.aicart.constants;

/**
 * 대화에서 LLM 이 고르는 동작 (서버가 할 수 있는 것만). 재료·알레르기·요리는 이름으로 받고, 코드가 지금 장바구니와 맞춰 본다.
 * 첫 요청의 조건에는 재료 동작 (EXCLUDE·HAVE·INCLUDE) 과 COOK_MYSELF·LOW_CALORIE 만 쓴다.
 */
public enum ChatActionType {
    /** 재료 빼기 (칸 OFF). 대상 = 재료 이름 */
    EXCLUDE,
    /** 집에 있음 (칸 HOME). 대상 = 재료 이름 */
    HAVE,
    /** 다시 넣기 (빠졌거나 집에 있다고 한 칸 → AUTO). 대상 = 재료 이름 */
    INCLUDE,
    /** 장바구니 전체를 완제품으로 */
    READY_MEAL,
    /** 완제품 말고 재료로 */
    COOK_MYSELF,
    /** 처음 추천으로 되돌리기 */
    RESET,
    /** 열량 낮게 켜기 (다이어트 중). 대상 없음 */
    LOW_CALORIE,
    /** 열량 낮게 끄기. 대상 없음 */
    NORMAL_CALORIE,
    /** 알레르기 추가. 대상 = 알레르기 이름 (코드가 23종으로 바꾼다) */
    ALLERGY,
    /** 다른 상품 보기 (화면이 그 재료의 후보를 연다). 대상 = 재료 이름 하나 */
    ALTERNATIVES,
    /** 묶음 상품 (모듬햄·양념 세트 등) 을 재료마다 따로 보기 (화면이 [재료별로 보기] 를 연다). 대상 = 그 묶음이 맡은 재료 이름 */
    BY_INGREDIENT,
    /** 결제 (바꾸지 않음. 서버가 지갑 잔액·필요한 금액을 돌려주고 화면이 확인을 받아 주문서로) */
    PAY,
    /** 지금 요리가 아닌 다른 요리. 대상 = 요리 이름 (새 대화로) */
    NEW_MENU,
    /** 할 수 없는 요청 (인분·수량·예산·맛 등). 대상 없음 */
    UNSUPPORTED;

    /** 재료 칸을 대상으로 하는 동작 */
    public boolean onIngredient() {
        return this == EXCLUDE || this == HAVE || this == INCLUDE || this == ALTERNATIVES || this == BY_INGREDIENT;
    }
}
