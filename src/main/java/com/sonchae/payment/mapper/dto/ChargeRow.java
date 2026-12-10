package com.sonchae.payment.mapper.dto;

import com.sonchae.payment.constants.ChargeStatus;
import com.sonchae.payment.constants.PgStatus;

/**
 * 충전 확정에 필요한 정보. {@code pg_transaction} 과 {@code wallet_charge} 를 조인해 한 번에 읽는다.
 *
 * @param amount 우리가 저장한 금액. <b>이 값을 토스에 보낸다</b> — 클라이언트가 보낸 값이 아니다
 * @param status 거래 진행 상태. 승인 진행 여부는 이쪽이 들고 있다
 * @param chargeStatus 잔액 반영 여부. 둘을 합쳐 "들었는데 반영 못 함" 을 식별한다
 */
public record ChargeRow(
        Long pgTransactionId,
        Long chargeId,
        Long userId,
        String pgOrderId,
        String pgPaymentKey,
        int amount,
        PgStatus status,
        ChargeStatus chargeStatus
) {
}
