package com.sonchae.aicart.constants;

/** 변경 한 번에서 상품이 빠진 이유. 화면·대화 답이 "왜 뺐는지" 를 이 값으로 말한다 */
public enum DraftRemovalReason {
    /** 사용자가 뺐다: 상품 빼기, 재료를 안 담음·집에 있음으로, 고정 풀기 */
    REQUESTED,
    /** 그 칸을 다른 상품으로 바꿨다 */
    SWAPPED,
    /** 이 대화의 알레르기 성분이 들어 있다 (표시·원재료에 걸림) */
    ALLERGY,
    /** 알레르기 표시가 없어 없다고 확인할 수 없다 (2026-12-21: ALLERGY 에서 나눔. 표시 없는 상품이 58% 라 대부분 이쪽) */
    UNCONFIRMED,
    /** 품절 */
    OUT_OF_STOCK,
    /** 직접 요리할 재료를 품은 대신할 상품이다 */
    DIY,
    /** 완제품 켜기·끄기로 장바구니를 처음부터 다시 꾸렸다 */
    REBUILT
}
