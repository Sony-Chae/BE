package com.sonchae.payment.mapper.dto;

import com.sonchae.payment.constants.PgPurpose;
import com.sonchae.payment.constants.PgStatus;

/**
 * 대사 대상. <b>우리 기준으로 너무 오래 머문 거래</b>다.
 *
 * <p>{@code V8} 주석의 쿼리({@code pg_status='DONE' AND status='REQUESTED'})로는 못 찾는다 —
 * {@code pg_status} 는 토스에게서 들었을 때만 채워지므로, 응답이 유실된 경우엔 NULL 이라
 * 그 조건에 걸리지 않는다. 정작 가장 위험한 경우를 놓친다.
 *
 * @param pgPaymentKey 있으면 토스에 물어볼 수 있다. <b>없으면 물어볼 수단이 없다</b> —
 *                     {@code orderId} 조회가 우리 키로 막혀 있기 때문이다.
 *                     없는 경우는 confirm 을 보내지 않았다는 뜻이므로 승인도 없다 → 만료 처리가 안전하다
 */
public record StaleTransactionRow(
        Long id,
        PgPurpose purpose,
        String pgOrderId,
        String pgPaymentKey,
        PgStatus status
) {

    /** 토스에 물어볼 수 있는가 */
    public boolean canQuery() {
        return pgPaymentKey != null;
    }
}
