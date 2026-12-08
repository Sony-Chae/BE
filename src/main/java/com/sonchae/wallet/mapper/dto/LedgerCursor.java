package com.sonchae.wallet.mapper.dto;

import com.sonchae.global.payload.code.error.WalletErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 원장 목록 커서. 최신순(id DESC) 하나뿐이라 id 만 담는다.
 *
 * <p>OrderCursor 와 구조가 같다 — 도메인별 에러 코드가 달라 지금은 따로 둔다.
 * 세 번째가 생기면 global 로 뽑는다.
 */
public record LedgerCursor(Long id) {

    public static LedgerCursor from(WalletLedgerRow last) {
        return new LedgerCursor(last.ledgerId());
    }

    public static LedgerCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return new LedgerCursor(Long.parseLong(raw));
        } catch (IllegalArgumentException e) {
            throw new GeneralException(WalletErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }
}
