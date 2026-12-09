package com.sonchae.coupon.mapper.dto;

import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 내 쿠폰 목록 커서. 정렬이 받은 순서 최신순(coupon_history.id DESC) 하나라
 * 직전 페이지 마지막 발급분의 id 만 담는다 (OrderCursor 와 같은 방식).
 */
public record MyCouponCursor(Long id) {

    public static MyCouponCursor from(MyCouponRow last) {
        return new MyCouponCursor(last.couponHistoryId());
    }

    /** 형식이 틀리면 400 */
    public static MyCouponCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return new MyCouponCursor(Long.parseLong(raw));
        } catch (IllegalArgumentException e) { // Base64 오류, 숫자 형식 오류
            throw new GeneralException(CouponErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }
}
