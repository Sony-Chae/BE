package com.sonchae.payment.mapper.dto;

import com.sonchae.payment.constants.PaymentStatus;
import com.sonchae.payment.constants.PgStatus;

/**
 * 토스 바로결제 확정에 필요한 정보. {@code order_payment} 와 {@code pg_transaction} 을 조인해 한 번에 읽는다.
 *
 * @param amount       우리가 저장한 금액. <b>이 값을 토스에 보낸다</b> — 클라이언트가 보낸 값이 아니다
 * @param pgStatus     외부 거래 진행 상태. 승인 진행 여부는 이쪽이 들고 있다
 * @param paymentStatus 결제 시도 상태. 둘을 합쳐 "승인했는데 반영 못 함" 을 식별한다
 */
public record PgPaymentRow(
        Long paymentId,
        Long orderId,
        Long pgTransactionId,
        String pgOrderId,
        String pgPaymentKey,
        int amount,
        PgStatus pgStatus,
        PaymentStatus paymentStatus
) {
}
