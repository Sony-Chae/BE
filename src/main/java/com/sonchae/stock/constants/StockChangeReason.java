package com.sonchae.stock.constants;

/** 재고가 변한 이유. stock_history.reason 에 들어간다. */
public enum StockChangeReason {

    /** 주문 결제로 차감 */
    ORDER_PAID,

    /** 주문 취소로 복구 */
    ORDER_CANCELED,

    /** 관리자 조정. ref_id 가 없다 */
    ADMIN_ADJUST
}
