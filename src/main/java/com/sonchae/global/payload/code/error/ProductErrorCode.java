package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum ProductErrorCode implements BaseCode {

    _PRODUCT_NOT_FOUND(HttpStatus.NOT_FOUND, "PRODUCT404-NOT_FOUND", "존재하지 않는 상품입니다."),
    _CATEGORY_NOT_FOUND(HttpStatus.NOT_FOUND, "CATEGORY404-NOT_FOUND", "존재하지 않는 카테고리입니다."),
    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "PRODUCT400-INVALID_CURSOR", "cursor 가 올바르지 않거나 현재 정렬과 맞지 않습니다. cursor 없이 처음부터 다시 조회해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
