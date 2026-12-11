package com.sonchae.payment.toss;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * 토스가 알려주는 실패 사유. <b>두 경로에서 같은 모양으로 온다.</b>
 *
 * <pre>
 * ① HTTP 에러 본문        { "code": "REJECT_CARD_COMPANY", "message": "..." }
 * ② Payment.failure      status=ABORTED 일 때 객체 안에 중첩된다
 * </pre>
 *
 * 둘 다 {@code pg_transaction.failure_code} · {@code failure_message} 에 적는다.
 * 우리 에러 코드가 아니라 <b>PG 가 말한 값</b>이다 — 사용자에게 보여주지 않고 운영·분쟁에 쓴다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossError(String code, String message) {
}
