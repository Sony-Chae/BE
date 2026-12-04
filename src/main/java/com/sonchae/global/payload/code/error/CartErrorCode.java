package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum CartErrorCode implements BaseCode {

    _CART_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "CART404-NOT_FOUND", "장바구니에 없는 상품입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
