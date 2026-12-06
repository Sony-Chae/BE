package com.sonchae.wallet.constants;

/**
 * 원장 한 줄이 가리키는 대상. 가리키는 테이블이 둘이라 FK 를 걸 수 없어
 * (ref_type, ref_id) 두 컬럼으로 표현한다.
 *
 * <p>uk_ledger_ref (ref_type, ref_id, type) 가 같은 건에 같은 종류를 두 번 기록하는 것을 막는다.
 */
public enum LedgerRefType {

    /** ref_id = wallet_charge.id */
    WALLET_CHARGE,

    /** ref_id = orders.id */
    ORDER
}
