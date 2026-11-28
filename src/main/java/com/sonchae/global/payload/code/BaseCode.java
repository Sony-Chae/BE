package com.sonchae.global.payload.code;

import org.springframework.http.HttpStatus;

public interface BaseCode {

    HttpStatus getHttpStatus();
    String getCode();
    String getMessage();

    default ReasonDTO getReason() {
        return new ReasonDTO(null, getCode(), getMessage());
    }

    default ReasonDTO getReasonHttpStatus() {
        return new ReasonDTO(getHttpStatus(), getCode(), getMessage());
    }
}
