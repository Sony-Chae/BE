package com.sonchae.global.payload.code;

import org.springframework.http.HttpStatus;

public record ReasonDTO(HttpStatus httpStatus, String code, String message) {
}
