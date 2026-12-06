package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum PaymentErrorCode implements BaseCode {

    /** status 가 PENDING 이 아니다 (이미 결제·취소) 또는 expires_at 이 지났다 */
    _ORDER_NOT_PAYABLE(HttpStatus.CONFLICT, "PAYMENT409-ORDER_NOT_PAYABLE",
            "결제할 수 없는 주문입니다. 이미 결제·취소되었거나 유효시간이 지났습니다."),

    _UNSUPPORTED_METHOD(HttpStatus.BAD_REQUEST, "PAYMENT400-UNSUPPORTED_METHOD",
            "지원하지 않는 결제 수단입니다. 현재는 WALLET 만 가능합니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
