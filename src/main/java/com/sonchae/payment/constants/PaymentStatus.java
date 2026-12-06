package com.sonchae.payment.constants;

/**
 * 결제 시도 상태. order_payment 는 "결제됨" 이 아니라 <b>결제 시도 한 건</b>을 담는다 —
 * 실패한 시도도 남는다 (fail_code).
 */
public enum PaymentStatus {

    /** 시도를 시작했다 */
    READY,

    /** 성공 */
    PAID,

    /** 실패. fail_code 에 사유가 남는다 */
    FAILED,

    /** 환불됨 */
    CANCELED
}
