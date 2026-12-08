package com.sonchae.order.exception;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.response.InsufficientItem;
import java.util.List;

/**
 * 주문서 생성 시 재고가 부족한 항목이 있을 때. 상품이 여러 개라 코드·메시지만으로는
 * 어떤 상품이 문제인지 알릴 수 없어 details 에 목록을 싣는다.
 *
 * <p>ExceptionAdvice 는 수정하지 않는다 — getErrorReasonHttpStatus() 를 오버라이드하면
 * 기존 GeneralException 핸들러가 그대로 이 값을 내보낸다.
 */
public class OrderStockException extends GeneralException {

    private final List<InsufficientItem> details;

    public OrderStockException(List<InsufficientItem> details) {
        super(StockErrorCode._OUT_OF_STOCK);
        this.details = details;
    }

    @Override
    public ReasonDTO getErrorReasonHttpStatus() {
        BaseCode code = getCode();
        return new ReasonDTO(code.getHttpStatus(), code.getCode(), code.getMessage(), details);
    }
}
