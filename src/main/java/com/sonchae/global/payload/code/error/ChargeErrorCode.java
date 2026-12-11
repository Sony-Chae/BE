package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 잔액 충전 실패. 주문 결제({@code PAYMENT*})와 분리한 이유는 실패 사유가 겹치지 않아서다 —
 * 섞으면 "어느 흐름의 실패인가" 를 코드만 보고 알 수 없다.
 *
 * <p><b>여기 없는 두 경우가 중요하다.</b>
 * <pre>
 * 이미 반영된 충전     에러가 아니다. 200 + 현재 잔액을 돌려준다
 *                   409 를 주면 사용자가 새로고침했을 때 "실패" 로 보이는데 실제로는 성공이다
 * 결과를 모르는 실패   PAYMENT503-PG_UNAVAILABLE 을 쓴다 (충전·결제 공용)
 *                   성공도 실패도 단정하지 않고 대사가 확정한다
 * </pre>
 */
@Getter
@AllArgsConstructor
public enum ChargeErrorCode implements BaseCode {

    /** 그 주문번호의 충전이 없거나 남의 것이다. 403 이 아닌 이유는 존재 여부를 노출하지 않기 위해서다 */
    _NOT_FOUND(HttpStatus.NOT_FOUND, "CHARGE404-NOT_FOUND",
            "충전 정보를 찾을 수 없습니다."),

    /** 클라이언트가 보낸 금액이 우리가 저장한 금액과 다르다. 위조이므로 토스를 호출하지 않는다 */
    _AMOUNT_MISMATCH(HttpStatus.CONFLICT, "CHARGE409-AMOUNT_MISMATCH",
            "충전 금액이 일치하지 않습니다."),

    /** 이미 실패·만료·취소된 충전이거나, 다른 요청이 승인을 진행 중이다 */
    _NOT_CONFIRMABLE(HttpStatus.CONFLICT, "CHARGE409-NOT_CONFIRMABLE",
            "진행할 수 없는 충전입니다. 이미 처리되었거나 유효시간이 지났습니다."),

    /** 토스가 승인을 거절했다 (카드사 거절·잔액 부족 등). 토스 코드를 details 에 담는다 */
    _DECLINED(HttpStatus.BAD_REQUEST, "CHARGE400-DECLINED",
            "결제가 거절되었습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
