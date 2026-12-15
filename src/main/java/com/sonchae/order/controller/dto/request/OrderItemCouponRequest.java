package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

@Schema(description = "상품 하나에 붙일 쿠폰 한 장")
public record OrderItemCouponRequest(

        @Schema(description = "주문서에 있는 상품 id", example = "1")
        @NotNull(message = "productId 는 필수입니다.")
        Long productId,

        @Schema(description = "쿠폰 발급 id (couponId 가 아니다)", example = "15")
        @NotNull(message = "couponHistoryId 는 필수입니다.")
        Long couponHistoryId
) {
}
