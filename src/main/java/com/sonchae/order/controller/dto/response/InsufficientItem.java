package com.sonchae.order.controller.dto.response;

import com.sonchae.order.mapper.dto.OrderTargetRow;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 재고가 부족해 주문서를 만들지 못한 항목. 409 응답의 details 에 담긴다.
 *
 * <p>available 은 <b>거절 시점</b>의 구매 가능 수량이다. 장바구니를 다시 조회하면 그보다
 * 더 줄었을 수도 있지만, 거절 사유를 설명하는 데는 거절 시점 값이 맞다.
 */
@Schema(description = "재고 부족 항목")
public record InsufficientItem(

        @Schema(example = "1") Long productId,
        @Schema(example = "서울우유 1L") String productName,
        @Schema(description = "주문하려던 수량", example = "5") int requested,
        @Schema(description = "거절 시점의 구매 가능 수량", example = "3") int available
) {
    public static InsufficientItem of(OrderTargetRow target, int requested) {
        return new InsufficientItem(target.productId(), target.productName(), requested, target.stockQuantity());
    }
}
