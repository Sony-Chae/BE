package com.sonchae.payment.toss;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.OffsetDateTime;

/**
 * 토스 Payment 객체에서 <b>우리가 쓰는 필드만</b> 받는다.
 * 응답 필드가 수십 개라 전부 매핑하지 않고, 원문은 {@link #rawBody} 로 들고 가 저장한다.
 *
 * <p>{@code paymentKey} 는 불투명한 값이다 — 접두사나 길이를 파싱·검증하지 않는다 (토스 문서 명시).
 *
 * @param status        READY(인증 전) · IN_PROGRESS(인증됨, 승인 대기) · DONE(승인 완료)
 *                      WAITING_FOR_DEPOSIT(가상계좌) · CANCELED · PARTIAL_CANCELED
 *                      ABORTED(승인 실패) · EXPIRED
 * @param totalAmount   총 결제 금액. 우리가 저장한 금액과 대조한다
 * @param balanceAmount 취소 가능 잔액. 부분 취소 후 남은 금액이라 환불 한도가 된다
 * @param approvedAt    ISO 8601 + 오프셋 ({@code 2026-12-10T00:31:35+09:00}). 승인 전 null
 * @param method        토스가 알려주는 실제 수단 (카드·간편결제 등). 우리가 고른 값이 아니다
 * @param failure       status=ABORTED 일 때만 채워진다
 * @param rawBody       응답 원문. {@code pg_transaction.raw_response} 에 적는다 —
 *                      분쟁의 증거이고, 우리가 필드를 잘못 매핑했을 때의 복구 수단이다.
 *                      토스가 보내는 값이 아니라 우리가 파싱 후 {@link #withRawBody} 로 채운다
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossPaymentResponse(
        String paymentKey,
        String orderId,
        String status,
        Integer totalAmount,
        Integer balanceAmount,
        String currency,
        OffsetDateTime approvedAt,
        String method,
        TossError failure,
        @JsonIgnore String rawBody
) {

    public TossPaymentResponse withRawBody(String body) {
        return new TossPaymentResponse(paymentKey, orderId, status, totalAmount, balanceAmount,
                currency, approvedAt, method, failure, body);
    }

    /** 승인 완료. 이 값일 때만 돈이 움직였다 */
    public boolean isDone() {
        return "DONE".equals(status);
    }

    /** 인증은 됐지만 승인 전. 돈이 안 움직였고 재confirm 으로 되살릴 수 있다 */
    public boolean isInProgress() {
        return "IN_PROGRESS".equals(status);
    }
}
