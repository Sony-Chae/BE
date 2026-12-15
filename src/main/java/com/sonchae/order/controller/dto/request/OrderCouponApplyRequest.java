package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;

@Schema(description = "주문서에 적용할 쿠폰 전체. 보낸 목록으로 통째로 바뀐다")
public record OrderCouponApplyRequest(

        @Schema(description = "쿠폰 발급 id 목록 (couponId 가 아니다). 빈 배열이면 쿠폰을 모두 뺀다", example = "[15, 18]")
        @NotNull(message = "couponHistoryIds 는 필수입니다.")
        List<@NotNull(message = "couponHistoryIds 에 null 을 넣을 수 없습니다.") Long> couponHistoryIds
) {
}
