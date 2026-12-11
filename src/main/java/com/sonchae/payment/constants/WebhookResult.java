package com.sonchae.payment.constants;

/**
 * 웹훅 처리 결과. 이 enum 이 값 목록의 진실이고 {@code V8} 주석은 작성 시점 기록이다
 * ({@code VARCHAR(20)} 이라 값 추가에 마이그레이션이 필요 없다).
 * {@code pg_webhook_log.process_result} 에 적는다 —
 * 중복으로 왔는지·순서가 뒤바뀌었는지·파싱을 틀렸는지를 사후에 알 수 있다.
 */
public enum WebhookResult {

    /** 잔액에 반영했다 */
    APPLIED,

    /** 이미 반영돼 있었다. 토스는 같은 이벤트를 최대 7회 재전송한다 */
    DUPLICATE,

    /** 아직 반영 대상이 아니다 (토스 쪽이 DONE 이 아니다). 정상이고 오류가 아니다 */
    SKIPPED,

    /**
     * 우리가 모르는 거래이거나, 본문이 우리 거래와 맞지 않는다.
     * <b>위조 웹훅이 여기로 떨어진다</b> — 조회 결과의 orderId·금액이 우리 것과 다르면 이 값이다.
     */
    UNMATCHED,

    /** 처리 중 실패했다. 대사 배치가 줍는다 */
    ERROR
}
