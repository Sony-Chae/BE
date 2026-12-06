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
