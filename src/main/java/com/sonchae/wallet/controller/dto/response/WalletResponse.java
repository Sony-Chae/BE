package com.sonchae.wallet.controller.dto.response;

import com.sonchae.wallet.mapper.dto.WalletRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;

/**
 * 지갑. balance 는 원장 합계의 스냅샷이다.
 *
 * <p>지갑 행이 없는 회원도 잔액 0 으로 응답한다 — 조회가 행을 만들지 않기 때문이다.
 * 그 경우 updatedAt 은 null 이다.
 */
@Schema(description = "지갑")
public record WalletResponse(

        @Schema(description = "현재 잔액 (원)", example = "13240") int balance,

        @Schema(description = "잔액이 마지막으로 변한 시각. 거래가 없으면 null")
        LocalDateTime updatedAt
) {
    public static WalletResponse from(WalletRow row) {
        return new WalletResponse(row.balance(), row.updatedAt());
    }

    /** 지갑 행이 아직 없는 회원 */
    public static WalletResponse empty() {
        return new WalletResponse(0, null);
    }
}
