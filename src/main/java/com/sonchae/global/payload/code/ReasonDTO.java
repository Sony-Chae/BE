package com.sonchae.global.payload.code;

import com.fasterxml.jackson.annotation.JsonInclude;
import org.springframework.http.HttpStatus;

/**
 * 실패 응답 본문.
 *
 * @param details 코드·메시지로 부족할 때만 채운다 (예: 주문서 생성 시 재고가 부족한 상품 목록).
 *                null 이면 JSON 에서 아예 빠지므로 기존 응답 모양은 바뀌지 않는다.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ReasonDTO(HttpStatus httpStatus, String code, String message, Object details) {

    /** details 가 없는 기존 호출부용 */
    public ReasonDTO(HttpStatus httpStatus, String code, String message) {
        this(httpStatus, code, message, null);
    }
}
