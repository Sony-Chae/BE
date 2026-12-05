package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum OrderErrorCode implements BaseCode {

    _ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "ORDER404-NOT_FOUND", "존재하지 않는 주문입니다."),

    /** cartItemIds 가 비었거나, 요청한 항목 중 내 장바구니에 없는 것이 섞여 있다 */
    _ORDER_INVALID_ITEMS(HttpStatus.BAD_REQUEST, "ORDER400-INVALID_ITEMS",
            "주문할 수 없는 장바구니 항목이 포함되어 있습니다."),

    _ORDER_NOT_CANCELABLE(HttpStatus.CONFLICT, "ORDER409-NOT_CANCELABLE",
            "이미 결제·취소·만료된 주문은 취소할 수 없습니다."),

    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "ORDER400-INVALID_CURSOR",
            "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
