package com.sonchae.payment.mapper.dto;

import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.PaymentStatus;

/** 결제 시도 한 건. 환불에서 "실제로 받은 금액" 과 수단을 읽는다. */
public record OrderPaymentRow(
        Long paymentId,
        Long orderId,
        PaymentMethod method,
        PaymentStatus status,
        int amount
) {
}
