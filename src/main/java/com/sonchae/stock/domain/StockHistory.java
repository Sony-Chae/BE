package com.sonchae.stock.domain;

import com.sonchae.stock.constants.StockChangeReason;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 재고 변동 이력. stock.quantity 만 보면 결과(음수)만 보이고 과정을 못 본다 —
 * 동시성 실험에서 "어떤 순서로 몇 개씩 깎였는지" 를 보여주는 증거가 된다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class StockHistory {

    private Long id;
    private Long productId;
    private int delta;
    private int quantityAfter;
    private StockChangeReason reason;
    private Long refId;

    /** 주문 환불로 복구. delta 는 양수다. */
    public static StockHistory orderCanceled(Long productId, int quantity, int quantityAfter, Long orderId) {
        return StockHistory.builder()
                .productId(productId)
                .delta(quantity)
                .quantityAfter(quantityAfter)
                .reason(StockChangeReason.ORDER_CANCELED)
                .refId(orderId)
                .build();
    }

    /** 주문 결제로 차감. delta 는 음수다. */
    public static StockHistory orderPaid(Long productId, int quantity, int quantityAfter, Long orderId) {
        return StockHistory.builder()
                .productId(productId)
                .delta(-quantity)
                .quantityAfter(quantityAfter)
                .reason(StockChangeReason.ORDER_PAID)
                .refId(orderId)
                .build();
    }

    /** 외부 결제 시작으로 점유. delta 는 음수다 (실제로 재고가 줄어든다). */
    public static StockHistory orderReserved(Long productId, int quantity, int quantityAfter, Long orderId) {
        return StockHistory.builder()
                .productId(productId)
                .delta(-quantity)
                .quantityAfter(quantityAfter)
                .reason(StockChangeReason.ORDER_RESERVED)
                .refId(orderId)
                .build();
    }

    /** 점유 해제. delta 는 양수다. */
    public static StockHistory orderReleased(Long productId, int quantity, int quantityAfter, Long orderId) {
        return StockHistory.builder()
                .productId(productId)
                .delta(quantity)
                .quantityAfter(quantityAfter)
                .reason(StockChangeReason.ORDER_RELEASED)
                .refId(orderId)
                .build();
    }

    /** 관리자 입고. delta 는 양수고 참조할 주문이 없다. */
    public static StockHistory restocked(Long productId, int quantity, int quantityAfter) {
        return StockHistory.builder()
                .productId(productId)
                .delta(quantity)
                .quantityAfter(quantityAfter)
                .reason(StockChangeReason.ADMIN_ADJUST)
                .build();
    }
}
