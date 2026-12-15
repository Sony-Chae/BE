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
            "지원하지 않는 결제 수단입니다. 현재는 WALLET 만 가능합니다."),

    /** status 가 PAID 가 아니다 (아직 결제 전이거나 이미 환불됨) */
    _ORDER_NOT_REFUNDABLE(HttpStatus.CONFLICT, "PAYMENT409-ORDER_NOT_REFUNDABLE",
            "환불할 수 없는 주문입니다. 결제되지 않았거나 이미 환불되었습니다."),

    /** 결제 수단이 WALLET 이 아니다. 토스 환불은 외부 취소 호출이 필요해 2-c 단계에서 지원한다 */
    _UNSUPPORTED_REFUND_METHOD(HttpStatus.BAD_REQUEST, "PAYMENT400-UNSUPPORTED_REFUND_METHOD",
            "현재는 잔액 결제만 환불할 수 있습니다."),

    /**
     * 타임아웃·DB 오류 등 예상 밖 실패. 트랜잭션이 통째로 롤백돼 <b>돈은 빠지지 않았고</b>
     * 주문은 PENDING 으로 남아 재시도가 안전하다. 그래서 500 이 아니라 503 으로 "다시 시도" 를 말한다.
     */
    _PAYMENT_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT503-UNAVAILABLE",
            "결제를 처리할 수 없습니다. 잠시 후 다시 시도해 주세요."),

    /**
     * 외부 PG 통신 실패. <b>돈이 움직였는지 알 수 없는 상태</b>라 성공·실패를 단정하지 않는다.
     * 대사·복구가 뒤에서 상태를 맞춘다.
     */
    _PG_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "PAYMENT503-PG_UNAVAILABLE",
            "결제 상태를 확인하고 있습니다. 잠시 후 다시 확인해 주세요.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
