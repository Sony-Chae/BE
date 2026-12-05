package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 주문서 생성 요청. 전체 주문도 id 를 전부 보낸다 —
 * 빈 배열·생략을 "전체 선택" 으로 해석하면 프론트 버그로 의도하지 않은 전체 주문이 생긴다.
 */
@Schema(description = "주문서 생성 요청")
public record OrderCreateRequest(

        @Schema(description = "주문할 장바구니 항목 id 목록. 전체 주문도 전부 명시한다", example = "[1, 2]")
        @NotEmpty(message = "주문할 장바구니 항목을 1개 이상 선택해야 합니다.")
        List<@NotNull(message = "장바구니 항목 id 는 필수입니다.") Long> cartItemIds
) {
}
