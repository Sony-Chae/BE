package com.sonchae.payment.domain;

import com.sonchae.payment.constants.PgProvider;
import com.sonchae.payment.constants.WebhookResult;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 웹훅 수신 로그. <b>원문을 먼저 적고 처리는 그 다음이다</b> —
 * 처리에 실패해도 무엇을 받았는지는 남아야 사후 추적이 된다.
 *
 * <p>{@code pg_transaction} 에 FK 를 걸지 않는다 (DDL 주석) —
 * 우리가 모르는 거래의 웹훅이 와도 수신 자체는 성공해야 한다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PgWebhookLog {

    private Long id;
    private PgProvider pgProvider;
    private String pgOrderId;
    private String pgPaymentKey;
    private String eventType;
    private String rawBody;

    /** 수신 직후에는 비어 있고, 처리 후 채워진다 */
    @Setter
    private WebhookResult processResult;

    public static PgWebhookLog received(String eventType, String pgOrderId,
                                        String pgPaymentKey, String rawBody) {
        return PgWebhookLog.builder()
                .pgProvider(PgProvider.TOSS)
                .eventType(eventType)
                .pgOrderId(pgOrderId)
                .pgPaymentKey(pgPaymentKey)
                .rawBody(rawBody)
                .build();
    }
}
