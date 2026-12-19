package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum AllergenErrorCode implements BaseCode {

    _UNKNOWN_ALLERGEN(HttpStatus.BAD_REQUEST, "ALLERGEN400-UNKNOWN", "없는 알레르기 id 가 있습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
