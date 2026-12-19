package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum AiCartErrorCode implements BaseCode {

    _INVALID_CURSOR(HttpStatus.BAD_REQUEST, "AICART400-INVALID_CURSOR", "cursor 가 올바르지 않습니다. cursor 없이 처음부터 다시 조회해주세요."),
    _MENU_INGREDIENT_NOT_FOUND(HttpStatus.NOT_FOUND, "AICART404-MENU_INGREDIENT", "메뉴 재료를 찾을 수 없습니다. 메뉴 재료를 다시 조회해주세요."),
    _NO_INGREDIENTS(HttpStatus.UNPROCESSABLE_CONTENT, "AICART422-NO_INGREDIENTS", "이 메뉴의 재료를 찾지 못했습니다. 메뉴 이름을 확인해주세요."),
    _INVALID_DRAFT_CHANGE(HttpStatus.BAD_REQUEST, "AICART400-INVALID_DRAFT_CHANGE", "초안에 적용할 수 없는 변경입니다. 초안을 다시 조회해주세요."),
    _DRAFT_NOT_FOUND(HttpStatus.NOT_FOUND, "AICART404-DRAFT", "장바구니 초안을 찾을 수 없습니다."),
    _NO_MENU(HttpStatus.UNPROCESSABLE_CONTENT, "AICART422-NO_MENU", "요청에서 만들 요리를 찾지 못했습니다. 요리 이름을 넣어 다시 요청해주세요."),
    _DRAFT_NOT_READY(HttpStatus.CONFLICT, "AICART409-DRAFT_NOT_READY", "장바구니를 준비 중이거나 준비하지 못한 초안입니다. 준비가 끝난 뒤 바꿀 수 있습니다."),
    _EMPTY_DRAFT(HttpStatus.UNPROCESSABLE_CONTENT, "AICART422-EMPTY_DRAFT", "초안에 담긴 상품이 없습니다."),
    _CART_CONFLICT(HttpStatus.CONFLICT, "AICART409-CART_CONFLICT", "장바구니에 이미 있는 상품이 있습니다. 더해서 담을지, 초안 수량으로 바꿀지 골라주세요."),
    _DRAFT_VERSION_CONFLICT(HttpStatus.CONFLICT, "AICART409-DRAFT_VERSION", "초안이 그 사이에 바뀌었습니다. 다시 조회한 뒤 시도해주세요."),
    _LLM_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AICART503-LLM", "AI 응답을 받지 못했습니다. 잠시 후 다시 시도해주세요."),
    _LLM_NOT_CONFIGURED(HttpStatus.SERVICE_UNAVAILABLE, "AICART503-LLM_CONFIG", "AI 기능이 설정되지 않았습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
