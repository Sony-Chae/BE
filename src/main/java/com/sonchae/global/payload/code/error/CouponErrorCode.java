package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum CouponErrorCode implements BaseCode {

    _COUPON_INVALID_PERIOD(HttpStatus.BAD_REQUEST, "COUPON400-INVALID_PERIOD",
            "쿠폰 기간이 올바르지 않습니다. 오픈 시각은 만료 시각보다 앞서야 하고, 만료 시각은 현재 이후여야 합니다."),
    _COUPON_INVALID_DISCOUNT(HttpStatus.BAD_REQUEST, "COUPON400-INVALID_DISCOUNT",
            "할인 규칙이 올바르지 않습니다. 정액은 정수 금액만 가능하고 최대 할인 금액을 둘 수 없으며, 정률은 100% 이하여야 합니다."),
    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "COUPON400-INVALID_CURSOR",
            "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요."),
    _COUPON_NOT_FOUND(HttpStatus.NOT_FOUND, "COUPON404-NOT_FOUND", "존재하지 않는 쿠폰입니다."),
    _COUPON_SOLD_OUT(HttpStatus.CONFLICT, "COUPON409-SOLD_OUT", "쿠폰이 모두 소진되었습니다."),
    _COUPON_ALREADY_ISSUED(HttpStatus.CONFLICT, "COUPON409-ALREADY_ISSUED", "이미 발급받은 쿠폰입니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
