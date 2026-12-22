package com.sonchae.order.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

/**
 * 주문서 생성 요청 — <b>상품 목록 + 사용자</b>가 입력이다.
 *
 * <p>상품 목록이 어디서 왔는지는 주문서가 알 필요가 없다 (aiCartDraftId 는 꼬리표일 뿐, 주문 내용을 바꾸지 않는다). 장바구니 화면에서 고른 것일 수도,
 * 상품 상세의 바로구매일 수도, AI 추천 조합일 수도 있다.
 * 특정 화면 흐름(장바구니 경유)을 API 계약에 박으면 다른 흐름이 전부 막힌다.
 *
 * <p>금액은 보내지 않는다 — 서버가 상품을 조회해 계산한다.
 * 수량은 클라이언트가 보내도 안전하다 (위조해도 그만큼 값을 내야 한다).
 */
@Schema(description = "주문서 생성 요청")
public record OrderCreateRequest(

        @Schema(description = "주문할 상품 목록. 같은 상품을 두 번 넣을 수 없다")
        @NotEmpty(message = "주문할 상품을 1개 이상 선택해야 합니다.")
        List<@Valid OrderItemRequest> items,
        @Schema(description = "이 주문을 만든 AI 장바구니 초안 id (AI 장보기에서 결제할 때만). 결제되면 그 초안이 '결제됨'으로 보인다. "
                + "내 초안이 아니면 무시한다", example = "12", nullable = true)
        Long aiCartDraftId
) {
    /** 장바구니·바로구매: 초안 없이 */
    public OrderCreateRequest(List<OrderItemRequest> items) {
        this(items, null);
    }
}
