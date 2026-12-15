package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "주문서에 적용할 쿠폰 전체. 보낸 목록으로 통째로 바뀐다")
public record OrderCouponApplyRequest(

        @Schema(description = "쿠폰을 붙일 상품 목록. 빈 배열이면 쿠폰을 모두 뺀다")
        @NotNull(message = "coupons 는 필수입니다.")
        List<@NotNull(message = "coupons 에 null 을 넣을 수 없습니다.") @Valid OrderItemCouponRequest> coupons
) {
}
