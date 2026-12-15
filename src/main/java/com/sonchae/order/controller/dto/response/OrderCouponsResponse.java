package com.sonchae.order.controller.dto.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "주문서에서 쓸 수 있는 쿠폰")
public record OrderCouponsResponse(
        @Schema(description = "주문 상품별 쿠폰") List<OrderItemCouponsResponse> items
) {
    public static OrderCouponsResponse from(List<OrderItemCouponsResponse> items) {
        return new OrderCouponsResponse(items);
    }
}
