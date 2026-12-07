package com.sonchae.coupon.mapper.dto;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Base64;

/**
 * 쿠폰 목록 무한스크롤 커서. 정렬이 (opens_at ASC, id ASC) 하나라 직전 페이지 마지막 쿠폰의 (opensAt, id) 만 담는다.
 * 클라이언트에는 "opensAt|id" 를 Base64URL 로 감싼 불투명 문자열로 내보낸다.
 */
public record CouponCursor(LocalDateTime opensAt, Long id) {

    private static final String DELIMITER = "|";

    public static CouponCursor from(Coupon last) {
        return new CouponCursor(last.getOpensAt(), last.getId());
    }

    /** 요청의 cursor 문자열을 해석한다. 형식이 틀리면 400. */
    public static CouponCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            String[] parts = raw.split("\\|", 2);
            if (parts.length != 2) {
                throw new GeneralException(CouponErrorCode._INVALID_CURSOR);
            }
            return new CouponCursor(LocalDateTime.parse(parts[0]), Long.parseLong(parts[1]));
        } catch (IllegalArgumentException | DateTimeParseException e) { // Base64·숫자·날짜 형식 오류
            throw new GeneralException(CouponErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        String raw = opensAt + DELIMITER + id;
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }
}
