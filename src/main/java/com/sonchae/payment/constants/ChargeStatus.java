package com.sonchae.payment.constants;

/**
 * 충전의 <b>잔액 반영 여부</b>만 본다. 외부 거래의 진행 상태는 {@code pg_transaction.status} 가 들고 있다.
 *
 * <pre>
 * READY   잔액에 반영되지 않았다
 * DONE    반영됐다 (원장 CHARGE 가 있다)
 * FAILED  반영되지 않고 끝났다
 * </pre>
 *
 * 그래서 {@code CONFIRMING} 같은 진행 상태가 여기에는 없다 — 한 사실을 두 곳에서 관리하지 않는다.
 */
public enum ChargeStatus {
    READY,
    DONE,
    FAILED
}
