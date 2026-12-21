package com.sonchae.aicart.constants;

/** 초안 안내 문구 종류. 화면은 text 를 그대로 보여 주고, 버튼·강조는 이 값으로 정한다 */
public enum DraftNoticeType {
    /** 덮어야 하는데 담을 상품이 없는 재료 */
    MISSING_INGREDIENT,
    /** 완제품 하나로 담음 ("직접 요리로" 바꿀 수 있다) */
    READY_MEAL,
    /** 완제품이 있지만 알레르기·표시 없음·품절로 못 담아 재료로 담음, 또는 직접 요리로 바꿔 완제품 없이 담음 */
    READY_MEAL_ABSENT,
    /** 여러 재료를 양념·재료 묶음 하나로 담음 */
    PARTIAL,
    /** 그 메뉴와 맞는 상품이 없어 비슷한 요리 (애매) 를 담음 */
    SIMILAR_DISH,
    /** 따로 담긴 재료가 담긴 다른 상품에 들어 있어 빼도 된다 */
    CONTAINED,
    /** 고정해 둔 상품을 알레르기·품절로 뺐다 (변경 응답에서만) */
    REMOVED_PINNED,
    /** 취향 재료는 담지 않았다. slotIds 로 "넣기" 버튼을 그린다 (담긴 상품에 들어 있는 재료는 빼고) */
    PREFERENCE_OFF,
    /** 기본 조미료는 담지 않았다 */
    BASIC_SEASONING,
    /** 집에 있다고 해서 담지 않았다 (칸 HOME) */
    AT_HOME,
    /** 필요한 재료인데 빼기로 해서 담지 않았다 (대화·✕·바꾸기로 뺀 칸) */
    EXCLUDED,
    /** 열량 낮게 (다이어트 중) 로 골랐다 */
    LOW_CALORIE
}
