package com.sonchae.order.constants;

/**
 * 주문 상태. DB 는 VARCHAR(20) 이고 CHECK 제약이 없다 —
 * 상태 추가가 DDL 변경 없이 되는 대신 전이 규칙을 애플리케이션이 전부 책임진다.
 *
 * <pre>
 * PENDING ─┬─> PAID
 *          ├─> CANCELED     사용자가 취소
 *          └─> EXPIRED      만료. 지금은 저장값을 바꾸지 않고 조회 시 파생 판정만 한다
 * </pre>
 */
public enum OrderStatus {

    /** 주문서. 결제 전 */
    PENDING,

    /** 결제 완료 */
    PAID,

    /** 취소됨 */
    CANCELED,

    /** 만료됨. 만료 배치가 없으므로 현재 구현에서 저장되지는 않는다 */
    EXPIRED;

    public boolean cancelable() {
        return this == PENDING;
    }
}
