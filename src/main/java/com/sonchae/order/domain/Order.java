package com.sonchae.order.domain;

import com.sonchae.order.constants.OrderStatus;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 주문. 금액은 전부 서버가 계산해 저장한다 (클라이언트가 보낸 금액은 받지 않는다).
 *
 * <pre>
 * total_amount = items_amount - discount_amount + shipping_amount
 * </pre>
 *
 * <p>expires_at 은 DB 가 계산한다 (애플리케이션 서버 시계에 의존하지 않게).
 * 그래서 이 객체의 expiresAt 은 INSERT 후 조회할 때 채워진다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class Order {

    private Long id;
    private Long userId;
    private OrderStatus status;
    private int itemsAmount;
    private int discountAmount;
    private int shippingAmount;
    private int totalAmount;
    private Long couponHistoryId;
    private LocalDateTime expiresAt;
    private LocalDateTime paidAt;
    private LocalDateTime canceledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /**
     * 주문서 생성. 쿠폰은 연결점만 두고 할인은 아직 적용하지 않는다 (discountAmount = 0).
     *
     * @param itemsAmount    order_item 의 unit_price * quantity 합 (상품 할인이 반영된 판매가 합계)
     * @param shippingAmount 배송비
     */
    public static Order create(Long userId, int itemsAmount, int shippingAmount) {
        int discountAmount = 0;
        return Order.builder()
                .userId(userId)
                .status(OrderStatus.PENDING)
                .itemsAmount(itemsAmount)
                .discountAmount(discountAmount)
                .shippingAmount(shippingAmount)
                .totalAmount(itemsAmount - discountAmount + shippingAmount)
                .build();
    }
}
