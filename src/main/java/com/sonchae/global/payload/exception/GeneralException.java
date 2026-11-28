package com.sonchae.global.payload.exception;

import com.sonchae.global.payload.code.BaseCode;
import com.sonchae.global.payload.code.ReasonDTO;
import lombok.Getter;

@Getter
public class GeneralException extends RuntimeException {

    private final BaseCode code;

    public GeneralException(BaseCode code) {
        super(code.getMessage());
        this.code = code;
    }

    public GeneralException(BaseCode code, Throwable e) {
        super(code.getMessage(), e);
        this.code = code;
    }

    public ReasonDTO getErrorReason() {
        return code.getReason();
    }

    public ReasonDTO getErrorReasonHttpStatus() {
        return code.getReasonHttpStatus();
    }
}
