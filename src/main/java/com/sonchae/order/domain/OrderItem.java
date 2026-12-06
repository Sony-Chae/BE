package com.sonchae.order.domain;

import com.sonchae.order.mapper.dto.OrderTargetRow;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 주문 상품. 상품명·정가·적용단가를 주문 시점 값으로 복사해 둔다 —
 * product.price 가 바뀌거나 할인 회차(product_discount)가 갈려도 과거 주문 금액이 흔들리지 않게.
 *
 * <p>originalPrice 와 unitPrice 를 함께 남기는 이유: unitPrice 만 남기면
 * "정가 얼마를 얼마 할인해 팔았나" 를 나중에 복원할 수 없다.
 */
@Getter
@Builder(access = AccessLevel.PRIVATE)
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class OrderItem {

    private Long id;
    private Long orderId;
    private Long productId;
    private String productName;
    private int originalPrice;
    private int unitPrice;
    private int quantity;
    private int discountAmount;

    /** 상품 정보를 주문 시점 스냅샷으로 복사한다. orderId 는 주문 INSERT 후 채운다. */
    public static OrderItem of(OrderTargetRow target, int quantity) {
        return OrderItem.builder()
                .productId(target.productId())
                .productName(target.productName())
                .originalPrice(target.originalPrice())
                .unitPrice(target.unitPrice())
                .quantity(quantity)
                .discountAmount(0)
                .build();
    }

    public void assignOrderId(Long orderId) {
        this.orderId = orderId;
    }

    public int lineAmount() {
        return unitPrice * quantity;
    }
}
