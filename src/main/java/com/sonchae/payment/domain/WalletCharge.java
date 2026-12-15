package com.sonchae.payment.domain;

import com.sonchae.payment.constants.ChargeStatus;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 충전 시도. 주문 결제의 {@code order_payment} 와 같은 역할이다 —
 * 시도를 기록하고 진행 상태를 들며, 확정된 돈은 {@code wallet_ledger} 에 적힌다.
 *
 * <p>{@code pg_transaction} 과 1:1 이다 ({@code uk_wallet_charge_pg_tx}).
 * 지금은 모든 충전이 PG 를 거친다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class WalletCharge {

    private Long id;
    private Long userId;
    private Long pgTransactionId;
    private int amount;
    private ChargeStatus status;

    /** 잔액에 반영되지 않은 상태로 시작한다. */
    public static WalletCharge start(Long userId, Long pgTransactionId, int amount) {
        return WalletCharge.builder()
                .userId(userId)
                .pgTransactionId(pgTransactionId)
                .amount(amount)
                .status(ChargeStatus.READY)
                .build();
    }
}
