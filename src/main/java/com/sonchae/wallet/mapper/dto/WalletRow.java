package com.sonchae.wallet.mapper.dto;

import java.time.LocalDateTime;

/** 지갑. balance 는 원장 합계의 스냅샷이다 (조회마다 전체 합산을 피하려고 따로 들고 간다). */
public record WalletRow(
        int balance,
        LocalDateTime updatedAt
) {
}
