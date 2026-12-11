package com.sonchae.payment.domain;

import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.PaymentStatus;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 주문 결제 시도. 수단과 무관하게 모든 주문 결제가 여기 남고, 실패 후 재시도가 있으므로
 * 주문 1건에 여러 행이 쌓인다.
 *
 * <p>amount 는 시도 시점 orders.total_amount 스냅샷이다 — 금액은 주문서가 확정했고
 * 결제는 재계산하지 않는다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class OrderPayment {

    private Long id;
    private Long orderId;
    private PaymentMethod method;
    private Long pgTransactionId;
    private PaymentStatus status;
    private int amount;
    private String failCode;

    /** 시도 시작. pgTransactionId 가 null 인 것은 "외부 PG 를 거치지 않았다" 는 사실 자체를 표현한다. */
    public static OrderPayment start(Long orderId, PaymentMethod method, int amount) {
        return OrderPayment.builder()
                .orderId(orderId)
                .method(method)
                .status(PaymentStatus.READY)
                .amount(amount)
                .build();
    }

    /** 외부 PG 를 거치는 시도. pg_transaction 과 1:1 로 묶인다 (uk_order_payment_pg_tx). */
    public static OrderPayment startWithPg(Long orderId, Long pgTransactionId, int amount) {
        return OrderPayment.builder()
                .orderId(orderId)
                .method(PaymentMethod.TOSS)
                .pgTransactionId(pgTransactionId)
                .status(PaymentStatus.READY)
                .amount(amount)
                .build();
    }
}
