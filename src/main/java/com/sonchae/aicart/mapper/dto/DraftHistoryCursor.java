package com.sonchae.aicart.mapper.dto;

import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/** 내역 커서. 최신순(id DESC) 하나뿐이라 직전 페이지 마지막 초안 id 만 담는다 (OrderCursor 와 같은 모양) */
public record DraftHistoryCursor(Long id) {

    public static DraftHistoryCursor from(DraftHistoryRow last) {
        return new DraftHistoryCursor(last.draftId());
    }

    /** 형식이 틀리면 400 */
    public static DraftHistoryCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return new DraftHistoryCursor(Long.parseLong(raw));
        } catch (IllegalArgumentException e) {
            throw new GeneralException(AiCartErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }
}
