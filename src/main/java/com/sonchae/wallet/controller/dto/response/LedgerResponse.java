package com.sonchae.wallet.controller.dto.response;

import com.sonchae.wallet.constants.LedgerRefType;
import com.sonchae.wallet.constants.LedgerType;
import com.sonchae.wallet.mapper.dto.WalletLedgerRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

@Schema(description = "잔액 변동 내역 한 줄")
public record LedgerResponse(

        @Schema(example = "1") Long ledgerId,

        @Schema(description = "CHARGE 충전 · PAYMENT 주문 결제 · REFUND 취소 환불", example = "PAYMENT")
        LedgerType type,

        @Schema(description = "변동액. 증가는 양수, 감소는 음수", example = "-13240") int amount,

        @Schema(description = "이 기록 직후 잔액", example = "6760") int balanceAfter,

        @Schema(description = "ORDER 면 refId 가 주문 id, WALLET_CHARGE 면 충전 id", example = "ORDER")
        LedgerRefType refType,

        @Schema(example = "1") Long refId,

        @Schema(description = "기록 시각 (KST)") LocalDateTime createdAt
) {
    public static LedgerResponse from(WalletLedgerRow row) {
        return new LedgerResponse(row.ledgerId(), row.type(), row.amount(),
                row.balanceAfter(), row.refType(), row.refId(), row.createdAt());
    }
}
