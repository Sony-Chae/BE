package com.sonchae.wallet.mapper.dto;

import com.sonchae.wallet.constants.LedgerRefType;
import com.sonchae.wallet.constants.LedgerType;
import java.time.LocalDateTime;

/** 원장 한 줄. balanceAfter 는 잔액이 어긋났을 때 어느 줄에서 깨졌는지 추적하는 데 쓴다. */
public record WalletLedgerRow(
        Long ledgerId,
        LedgerType type,
        int amount,
        int balanceAfter,
        LedgerRefType refType,
        Long refId,
        LocalDateTime createdAt
) {
}
