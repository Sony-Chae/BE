package com.sonchae.order.mapper.dto;

import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 주문 목록 커서. 직전 페이지 마지막 주문의 id 만 담는다 —
 * 주문 목록은 최신순(id DESC) 하나뿐이라 정렬 키가 따로 없다.
 *
 * <p>클라이언트에는 Base64URL 로 감싼 불투명 문자열로 내보낸다. 값을 그대로 노출하면
 * 프론트가 "id 를 직접 계산해도 되겠다" 고 쓰기 시작해 나중에 커서 내용을 바꿀 수 없다.
 *
 * <p>정렬 옵션이 생기면 ProductCursor 처럼 정렬 키를 더한다. 그때도 클라이언트가
 * 보는 모양(불투명 문자열)은 바뀌지 않는다.
 */
public record OrderCursor(Long id) {

    public static OrderCursor from(OrderSummaryRow last) {
        return new OrderCursor(last.orderId());
    }

    /** 형식이 틀리면 400. 값을 신뢰하지 않고 숫자로 파싱되는지 확인한다. */
    public static OrderCursor decode(String encoded) {
        try {
            String raw = new String(Base64.getUrlDecoder().decode(encoded), StandardCharsets.UTF_8);
            return new OrderCursor(Long.parseLong(raw));
        } catch (IllegalArgumentException e) { // Base64 오류, 숫자 형식 오류
            throw new GeneralException(OrderErrorCode._INVALID_CURSOR);
        }
    }

    public String encode() {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(String.valueOf(id).getBytes(StandardCharsets.UTF_8));
    }
}
