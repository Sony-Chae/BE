package com.sonchae.wallet.domain;

import com.sonchae.wallet.constants.LedgerRefType;
import com.sonchae.wallet.constants.LedgerType;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 원장 한 줄. 잔액이 <b>실제로 변한 사건만</b> 기록한다.
 * balanceAfter 는 잔액이 어긋났을 때 어느 줄에서 깨졌는지 추적하는 데 쓴다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class WalletLedger {

    private Long id;
    private Long userId;
    private LedgerType type;
    private int amount;
    private int balanceAfter;
    private LedgerRefType refType;
    private Long refId;

    /**
     * 주문 환불로 잔액이 늘었다. amount 는 양수로 기록한다.
     *
     * <p>PAYMENT 행을 지우거나 상계하지 않는다 — 환불은 삭제가 아니라 반대 방향의 새 거래다.
     * 그래서 같은 주문에 PAYMENT 와 REFUND 두 줄이 남는다.
     * uk_ledger_ref (ref_type, ref_id, type) 가 종류별로 한 줄씩만 허용하므로 이중 환불이 막힌다.
     */
    public static WalletLedger refund(Long userId, int amount, int balanceAfter, Long orderId) {
        return WalletLedger.builder()
                .userId(userId)
                .type(LedgerType.REFUND)
                .amount(amount)
                .balanceAfter(balanceAfter)
                .refType(LedgerRefType.ORDER)
                .refId(orderId)
                .build();
    }

    /** 주문 결제로 잔액이 줄었다. amount 는 음수로 기록한다. */
    public static WalletLedger payment(Long userId, int amount, int balanceAfter, Long orderId) {
        return WalletLedger.builder()
                .userId(userId)
                .type(LedgerType.PAYMENT)
                .amount(-amount)
                .balanceAfter(balanceAfter)
                .refType(LedgerRefType.ORDER)
                .refId(orderId)
                .build();
    }
}
