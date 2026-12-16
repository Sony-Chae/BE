package com.sonchae.order.mapper.dto;

import com.sonchae.order.constants.OrderStatus;
import com.sonchae.payment.constants.PaymentMethod;
import java.time.LocalDateTime;

/**
 * 주문 한 건. payable 은 DB 가 NOW() 로 판정한 값이다 —
 * 애플리케이션 서버 시계에 의존하지 않게 하려고 SQL 에서 계산한다.
 */
public record OrderRow(
        Long orderId,
        OrderStatus status,
        boolean payable,
        long secondsUntilExpire,
        int itemsAmount,
        int discountAmount,
        int shippingAmount,
        int totalAmount,
        LocalDateTime expiresAt,
        LocalDateTime paidAt,
        LocalDateTime canceledAt,
        LocalDateTime createdAt,
        PaymentMethod paidMethod
) {
}
