package com.sonchae.payment.constants;

/** 결제 수단. order_payment.method 에 들어간다. */
public enum PaymentMethod {

    /** 잔액 차감. 외부 호출이 없어 로컬 트랜잭션으로 완결된다 */
    WALLET,

    /** 토스 바로결제. 외부 승인이 끼어 대사·보상이 필요하다 (2-c 단계, 아직 미지원) */
    TOSS
}
