package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum CouponErrorCode implements BaseCode {

    _COUPON_INVALID_PERIOD(HttpStatus.BAD_REQUEST, "COUPON400-INVALID_PERIOD",
            "쿠폰 기간이 올바르지 않습니다. 오픈 시각은 마감 시각보다 앞서야 하고, 마감 시각은 현재 이후여야 합니다."),
    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "COUPON400-INVALID_CURSOR",
            "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요."),
    _COUPON_NOT_FOUND(HttpStatus.NOT_FOUND, "COUPON404-NOT_FOUND", "존재하지 않는 쿠폰입니다."),
    _COUPON_NOT_OPEN(HttpStatus.CONFLICT, "COUPON409-NOT_OPEN", "아직 오픈되지 않은 쿠폰입니다."),
    _COUPON_CLOSED(HttpStatus.CONFLICT, "COUPON409-CLOSED", "발급이 마감된 쿠폰입니다."),
    _COUPON_SOLD_OUT(HttpStatus.CONFLICT, "COUPON409-SOLD_OUT", "쿠폰이 모두 소진되었습니다."),
    _COUPON_ALREADY_ISSUED(HttpStatus.CONFLICT, "COUPON409-ALREADY_ISSUED", "이미 발급받은 쿠폰입니다."),
    _COUPON_NOT_APPLICABLE(HttpStatus.BAD_REQUEST, "COUPON400-NOT_APPLICABLE", "주문서에 이 쿠폰을 쓸 수 있는 상품이 없습니다."),
    _COUPON_MIN_AMOUNT_NOT_MET(HttpStatus.BAD_REQUEST, "COUPON400-MIN_AMOUNT_NOT_MET", "쿠폰 최소 구매 금액을 채우지 못했습니다."),
    _COUPON_ALREADY_USED(HttpStatus.CONFLICT, "COUPON409-ALREADY_USED", "이미 사용한 쿠폰입니다."),
    _COUPON_USAGE_EXPIRED(HttpStatus.CONFLICT, "COUPON409-USAGE_EXPIRED", "사용 기한이 지난 쿠폰입니다."),
    _COUPON_ISSUE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "COUPON503-ISSUE_UNAVAILABLE",
            "쿠폰 발급 신청을 처리하지 못했습니다. 잠시 후 다시 시도해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
