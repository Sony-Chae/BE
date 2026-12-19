package com.sonchae.aicart.constants;

/**
 * 재료 하나의 후보 상태. 후보가 없으면 어느 단계에서 다 빠졌는지 알려준다 (검사 순서대로).
 */
public enum CandidateStatus {
    /** 후보가 1개 이상 */
    AVAILABLE,
    /** 소분류·검색어에 맞는 상품이 없다 (우리가 안 파는 재료) */
    NOT_IN_CATALOG,
    /** 검색된 상품은 있지만 이 요리에 맞다고 판정된 상품이 없다 (LLM 판정이 있을 때만) */
    NO_FIT,
    /** 맞는 상품은 있지만 전부 재고 0 */
    OUT_OF_STOCK,
    /** 재고 있는 상품이 전부 알레르기 포함으로 빠졌다 */
    ALL_EXCLUDED_BY_ALLERGY,
    /** 알레르기 포함은 아니지만 남은 상품이 전부 "확인 필요" (표시 없음 + 원재료 여러 가지) 라 빠졌다 */
    NEEDS_CONFIRMATION,
    /** 남은 상품을 요청의 excludeProductIds 로 전부 뺐다 */
    ALL_EXCLUDED_BY_REQUEST
}
