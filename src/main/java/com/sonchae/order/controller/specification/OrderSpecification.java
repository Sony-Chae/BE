package com.sonchae.order.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.response.OrderResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "주문", description = "주문서 생성·조회 API (인증 필요)")
public interface OrderSpecification {

    @Operation(summary = "주문서 생성",
            description = "**상품 목록**으로 주문서를 만들고 금액을 확정합니다.\n\n"
                    + "- 상품 목록이 어디서 왔는지는 상관없습니다 — 장바구니에서 고른 것, 상품 상세의 바로구매, "
                    + "AI 추천 조합 모두 같은 요청입니다\n"
                    + "- **금액은 서버가 계산합니다.** 클라이언트가 보낸 금액은 받지 않습니다\n"
                    + "- 같은 상품을 두 번 보내면 400. 수량으로 합쳐서 보내세요\n"
                    + "- 없는 상품이 섞이면 404 (부분 주문 없이 전체 거절)\n"
                    + "- 재고가 부족한 항목이 있으면 409 이고, `details` 에 어떤 상품이 몇 개까지 가능한지 담깁니다\n"
                    + "- **재고를 예약하지 않습니다.** 생성 시 재고 검증은 빠른 실패용이고 보장이 아닙니다. "
                    + "결제 시점에 다시 판정합니다\n"
                    + "- 장바구니를 건드리지 않습니다 (결제 완료 시점에 정리합니다)\n"
                    + "- 유효시간 10분. 만료되면 `status=PENDING` 이지만 `payable=false` 가 됩니다")
    @ApiResponse(responseCode = "201", description = "생성 성공 (주문서 전체)")
    @ApiResponse(responseCode = "400", description = "items 가 비었거나 같은 상품 중복 (ORDER400-DUPLICATE_ITEM)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (STOCK409-OUT_OF_STOCK). "
            + "details = [{ productId, productName, requested, available }]",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderResponse> createOrder(@Parameter(hidden = true) Long userId,
                                             OrderCreateRequest request);

    @Operation(summary = "주문서 상세 조회",
            description = "주문 상품·금액 구성과 `payable`(지금 결제 가능한가)을 반환합니다. "
                    + "타인의 주문은 404 입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderResponse> getOrder(@Parameter(hidden = true) Long userId,
                                           @Parameter(description = "주문 id", example = "1") Long orderId);

    @Operation(summary = "주문 취소",
            description = "주문서를 취소하고 바뀐 주문을 반환합니다.\n\n"
                    + "- 지금은 `PENDING` 만 취소할 수 있습니다. 결제된 주문의 취소(환불)는 결제 구현 후입니다\n"
                    + "- 만료된 주문서(`PENDING` + `payable=false`)도 취소할 수 있습니다 "
                    + "(목록에서 치우는 행위이고 되돌릴 자원이 없습니다)\n"
                    + "- 재고를 예약하지 않으므로 반환할 재고가 없습니다")
    @ApiResponse(responseCode = "200", description = "취소 성공 (바뀐 주문)")
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "이미 결제·취소된 주문 (ORDER409-NOT_CANCELABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderResponse> cancelOrder(@Parameter(hidden = true) Long userId,
                                              @Parameter(description = "주문 id", example = "1") Long orderId);
}
