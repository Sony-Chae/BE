package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum OrderErrorCode implements BaseCode {

    _ORDER_NOT_FOUND(HttpStatus.NOT_FOUND, "ORDER404-NOT_FOUND", "존재하지 않는 주문입니다."),

    /** 같은 상품을 두 번 보냈다 (uk_order_item 위반을 사전에 막는다) */
    _ORDER_DUPLICATE_ITEM(HttpStatus.BAD_REQUEST, "ORDER400-DUPLICATE_ITEM",
            "같은 상품을 두 번 주문할 수 없습니다. 수량으로 합쳐서 보내주세요."),

    _ORDER_ITEM_NOT_FOUND(HttpStatus.NOT_FOUND, "ORDER404-ITEM_NOT_FOUND", "주문서에 없는 상품입니다."),
    _ORDER_DUPLICATE_ITEM_COUPON(HttpStatus.BAD_REQUEST, "ORDER400-DUPLICATE_ITEM_COUPON",
            "상품 하나에는 쿠폰을 1장만 사용할 수 있습니다."),
    _ORDER_DUPLICATE_COUPON(HttpStatus.BAD_REQUEST, "ORDER400-DUPLICATE_COUPON",
            "같은 쿠폰을 여러 상품에 사용할 수 없습니다."),

    _ORDER_NOT_CANCELABLE(HttpStatus.CONFLICT, "ORDER409-NOT_CANCELABLE",
            "이미 결제·취소·만료된 주문은 취소할 수 없습니다."),

    /**
     * 외부 결제 승인이 진행 중이라 취소할 수 없다.
     * {@code _ORDER_NOT_CANCELABLE}("이미 끝났다")과 분리한 이유는 <b>사용자 행동이 다르다</b>는 것이다 —
     * 이쪽은 잠시 뒤 다시 시도하면 되고, 승인이 끝나면 환불로 취소할 수 있다.
     */
    _ORDER_PAYMENT_IN_PROGRESS(HttpStatus.CONFLICT, "ORDER409-PAYMENT_IN_PROGRESS",
            "결제가 진행 중입니다. 잠시 후 다시 시도해 주세요."),

    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "ORDER400-INVALID_CURSOR",
            "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
