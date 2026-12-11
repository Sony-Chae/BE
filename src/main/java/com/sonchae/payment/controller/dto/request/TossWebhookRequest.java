package com.sonchae.payment.controller.dto.request;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.sonchae.payment.toss.TossPaymentResponse;

/**
 * 토스 웹훅 본문.
 *
 * <pre>
 * { "eventType": "PAYMENT_STATUS_CHANGED",
 *   "createdAt": "2022-01-01T00:00:00.000000",
 *   "data": { ...Payment 객체 전체... } }
 * </pre>
 *
 * <p>{@code data} 가 Payment 객체라서 {@link TossPaymentResponse} 를 그대로 재사용한다.
 *
 * <p><b>이 본문의 값을 믿지 않는다.</b> 인증 없는 공개 엔드포인트이므로 누구나 보낼 수 있고,
 * {@code status: "DONE"} 을 위조하면 무료 충전이 된다. 그래서 {@code orderId} 로 우리 거래를
 * 찾는 데만 쓰고, <b>승인 여부는 토스에 직접 조회해 확인</b>한다.
 *
 * @param createdAt 웹훅 생성 시각. Payment 의 approvedAt 과 달리 <b>오프셋이 없다</b>
 *                  ({@code 2022-01-01T00:00:00.000000}) — 쓰지 않고 원문으로만 남긴다
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TossWebhookRequest(
        String eventType,
        String createdAt,
        TossPaymentResponse data
) {

    public String orderId() {
        return data == null ? null : data.orderId();
    }

    public String paymentKey() {
        return data == null ? null : data.paymentKey();
    }
}
