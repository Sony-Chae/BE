package com.sonchae.payment.constants;

/**
 * PG 거래에 대한 <b>우리 판단</b>. 토스가 말하는 상태는 {@code pg_status} 에 원문으로 따로 적는다 —
 * 둘을 비교해 "PG 는 승인했는데 우리 DB 는 반영 못 한" 사고를 기계적으로 찾는다.
 *
 * <p>이 enum 이 상태 목록의 진실이다. {@code V8__create_pg_transaction.sql} 의 주석은
 * 작성 시점의 기록이고, 이미 적용된 마이그레이션은 수정하지 않는다.
 *
 * <p><b>돈이 움직였을 가능성</b>으로 읽으면 이렇게 갈린다.
 * <pre>
 * REQUESTED    confirm 을 보내지 않았다. 승인이 없으므로 돈이 안 움직였다 → 만료 처리해도 안전
 * CONFIRMING   confirm 을 보냈고 결과를 모른다 → 반드시 조회해서 확인해야 한다
 * APPROVED     승인됐다. 돈이 움직였다
 * FAILED       확정 실패. 재시도 불가 응답(400·401·403)을 받았을 때만 적는다
 * CANCELED     취소됐다
 * EXPIRED      결제창을 닫았거나 세션이 만료됐다
 * </pre>
 *
 * <p><b>500·타임아웃을 FAILED 로 적지 않는다.</b> 상태를 모르는 것이지 실패한 것이 아니고,
 * FAILED 로 적으면 대사 대상에서 빠져 토스가 승인한 돈이 영구히 사라진다.
 */
public enum PgStatus {
    REQUESTED,
    CONFIRMING,
    APPROVED,
    FAILED,
    CANCELED,
    EXPIRED
}
