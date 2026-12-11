package com.sonchae.stock.constants;

/** 재고가 변한 이유. stock_history.reason 에 들어간다. */
public enum StockChangeReason {

    /** 주문 결제로 차감. 잔액 결제는 시작=완료라 이 한 줄로 끝난다 */
    ORDER_PAID,

    /**
     * 외부 결제 시작으로 점유(차감). <b>아직 팔린 것이 아니다.</b>
     *
     * <p>토스 바로결제는 승인이 외부에 있어 "시작" 과 "완료" 가 벌어진다.
     * 그 사이에 재고를 확보해 두지 않으면 승인 성공 후 품절이 드러나 "돈을 받고 취소" 해야 한다 —
     * 복구 불가능한 상태다. 묶인 재고는 시간이 지나면 풀리므로 복구 가능한 쪽으로 위험을 옮긴다.
     *
     * <p>확정되면 이 행을 고치지 않고 그대로 둔다 — 점유였다가 확정됐다는 이력이 남는다.
     * "팔렸는가" 는 {@code orders.status} 가 진실이고, 이 테이블은 "재고가 왜 변했나" 만 기록한다.
     */
    ORDER_RESERVED,

    /** 점유 해제로 복구. 승인 실패·사용자 이탈·주문서 만료 */
    ORDER_RELEASED,

    /** 주문 취소로 복구 */
    ORDER_CANCELED,

    /** 관리자 조정. ref_id 가 없다 */
    ADMIN_ADJUST
}
