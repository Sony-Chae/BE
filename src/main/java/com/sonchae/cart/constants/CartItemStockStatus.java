package com.sonchae.cart.constants;

/**
 * 장바구니 항목의 재고 상태. 저장하지 않고 조회할 때마다 (현재 재고, 담은 수량)으로 계산한다.
 *
 * <p>네 상태는 상호 배타적이다. 불린 두 개(품절 여부 · 초과 여부)로 두면
 * {@code 품절이면서 초과가 아닌} 표현 불가능한 조합이 생긴다.
 *
 * <p><b>표시용 값이다.</b> 조회한 1초 뒤에 틀릴 수 있다.
 * 주문 가능 여부의 진실은 결제 트랜잭션의 조건부 UPDATE 뿐이다.
 */
public enum CartItemStockStatus {

    /** 재고 0. 주문할 수 없다 (상품 API 의 soldOut 과 같은 뜻) */
    SOLD_OUT,

    /** 재고가 담은 수량보다 적다. 수량을 줄이면 주문할 수 있다 */
    INSUFFICIENT,

    /** 담은 수량은 살 수 있지만 재고가 임계값 미만이다. "N개 남음" 안내용 */
    LOW_STOCK,

    /** 재고가 넉넉하다. 별도 안내가 필요 없다 */
    SUFFICIENT;

    /**
     * 이 수량 미만이면 LOW_STOCK. UX 문구 기준이라 서버 배포에 묶이는 것이 단점이지만,
     * 판정 규칙을 한 곳에 두는 쪽을 택했다. 바뀔 일이 생기면 설정으로 뺀다.
     */
    private static final int LOW_STOCK_THRESHOLD = 10;

    public static CartItemStockStatus of(int stockQuantity, int quantity) {
        if (stockQuantity <= 0) {
            return SOLD_OUT;
        }
        if (stockQuantity < quantity) {
            return INSUFFICIENT;
        }
        if (stockQuantity < LOW_STOCK_THRESHOLD) {
            return LOW_STOCK;
        }
        return SUFFICIENT;
    }

    /** 담은 수량 그대로 주문할 수 있는 상태인가. 주문서 생성 검증에서 쓴다 */
    public boolean purchasable() {
        return this == LOW_STOCK || this == SUFFICIENT;
    }
}
