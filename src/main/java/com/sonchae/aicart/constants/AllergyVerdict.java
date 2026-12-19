package com.sonchae.aicart.constants;

/** 사용자 알레르기 기준으로 본 상품 하나의 판정 */
public enum AllergyVerdict {
    /** 표시나 원재료 키워드에 사용자 알레르기가 걸렸다 → 뺀다 */
    PRESENT,
    /** 없다고 볼 근거가 있다 (표시가 있고 표시·원재료 어디에도 안 걸림) → 보여준다 */
    ABSENT,
    /** 표시가 없어 없다고 장담 못 한다 (원재료가 한 가지여도) → "확인 필요" 로 뺀다 */
    UNCONFIRMED
}
