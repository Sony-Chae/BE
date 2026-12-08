package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum WalletErrorCode implements BaseCode {

    _INSUFFICIENT_BALANCE(HttpStatus.CONFLICT, "WALLET409-INSUFFICIENT_BALANCE",
            "잔액이 부족합니다."),

    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "WALLET400-INVALID_CURSOR",
            "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
