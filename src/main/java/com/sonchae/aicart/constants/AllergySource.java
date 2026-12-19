package com.sonchae.aicart.constants;

/** 후보를 거른 알레르기가 어디서 왔는지. 화면의 "적용한 건강 조건" 표시에 쓴다 */
public enum AllergySource {
    /** 회원이 저장한 알레르기 (요청에 allergies 가 없을 때) */
    SAVED,
    /** 이번 요청이 보낸 알레르기 ("이 대화에서만" 적용) */
    REQUEST
}
