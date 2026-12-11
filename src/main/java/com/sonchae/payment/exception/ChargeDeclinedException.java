package com.sonchae.payment.exception;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.toss.TossError;

/**
 * 토스가 승인을 거절했다. 사용자에게는 "결제가 거절되었습니다" 만 보이고,
 * <b>토스가 준 코드는 details 에 싣는다</b> — 운영에서 거절 사유 분포를 보고 CS 에 답하려면 필요하다.
 *
 * <p>{@code ExceptionAdvice} 는 수정하지 않는다 — {@code getErrorReasonHttpStatus()} 를
 * 오버라이드하면 기존 {@code GeneralException} 핸들러가 그대로 내보낸다
 * ({@code OrderStockException} 과 같은 방식).
 */
public class ChargeDeclinedException extends GeneralException {

    private final transient TossError details;

    public ChargeDeclinedException(TossError details) {
        super(ChargeErrorCode._DECLINED);
        this.details = details;
    }

    @Override
    public ReasonDTO getErrorReasonHttpStatus() {
        BaseCode code = getCode();
        return new ReasonDTO(code.getHttpStatus(), code.getCode(), code.getMessage(), details);
    }
}
