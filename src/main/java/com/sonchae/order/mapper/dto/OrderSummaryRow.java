package com.sonchae.order.mapper.dto;

import com.sonchae.order.constants.OrderStatus;
import java.time.LocalDateTime;

/** 주문 목록 한 줄. 상품 정보는 별도 쿼리로 읽어 자바에서 묶는다 (행마다 서브쿼리를 돌리지 않게). */
public record OrderSummaryRow(
        Long orderId,
        OrderStatus status,
        boolean payable,
        int totalAmount,
        LocalDateTime expiresAt,
        LocalDateTime createdAt
) {
}
