package com.sonchae.global.payload.code.error;

import com.sonchae.global.payload.code.BaseCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 재고 부족은 장바구니 담기·주문서 생성·결제 세 군데에서 같은 의미로 쓰이므로
 * CartErrorCode·OrderErrorCode 가 아니라 재고 자체의 코드로 둔다.
 */
@Getter
@AllArgsConstructor
public enum StockErrorCode implements BaseCode {

    _OUT_OF_STOCK(HttpStatus.CONFLICT, "STOCK409-OUT_OF_STOCK", "재고가 부족합니다."),
    _STOCK_AVAILABLE(HttpStatus.CONFLICT, "STOCK409-AVAILABLE", "지금 구매할 수 있는 상품입니다. 품절일 때만 재입고 알림을 신청할 수 있습니다."),
    _RESTOCK_ALREADY_SUBSCRIBED(HttpStatus.CONFLICT, "STOCK409-RESTOCK_ALREADY_SUBSCRIBED", "이미 재입고 알림을 신청했습니다.");

    private final HttpStatus httpStatus;
    private final String code;
    private final String message;
}
