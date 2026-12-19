package com.sonchae.aicart.exception;

import com.sonchae.aicart.controller.dto.response.CartConflictItem;
import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;

/** 초안 상품 중 장바구니에 이미 있는 것이 있어 사용자가 더할지·바꿀지 골라야 한다. 어떤 상품인지 details 에 싣는다 */
public class DraftCartConflictException extends GeneralException {

    private final List<CartConflictItem> details;

    public DraftCartConflictException(List<CartConflictItem> details) {
        super(AiCartErrorCode._CART_CONFLICT);
        this.details = List.copyOf(details);
    }

    @Override
    public ReasonDTO getErrorReasonHttpStatus() {
        BaseCode code = getCode();
        return new ReasonDTO(code.getHttpStatus(), code.getCode(), code.getMessage(), details);
    }
}
