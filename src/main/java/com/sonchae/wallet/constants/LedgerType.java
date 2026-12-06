package com.sonchae.wallet.constants;

/**
 * 원장 기록 종류. wallet_ledger 에는 <b>잔액이 실제로 변한 사건만</b> 들어간다 —
 * 시도·실패는 order_payment·wallet_charge 쪽에 남는다.
 *
 * <p>토스 바로결제는 잔액을 거치지 않으므로 원장에 들어오지 않는다.
 */
public enum LedgerType {

    /** 충전. amount 양수 */
    CHARGE,

    /** 주문 결제. amount 음수 */
    PAYMENT,

    /** 주문 취소로 인한 잔액 복구. amount 양수 */
    REFUND
}
