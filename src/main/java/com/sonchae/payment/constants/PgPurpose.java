package com.sonchae.payment.constants;

/**
 * PG 거래의 용도. <b>토스 입장에서 둘은 완전히 같은 결제</b>이고,
 * 우리가 그 결과를 어디에 적는지만 다르다 — 그 구분이 사는 유일한 자리다.
 *
 * <pre>
 * WALLET_CHARGE   wallet_charge + 원장 CHARGE  →  잔액이 는다
 * ORDER_PAYMENT   order_payment + orders PAID  →  잔액을 거치지 않는다
 * </pre>
 */
public enum PgPurpose {
    WALLET_CHARGE,
    ORDER_PAYMENT
}
