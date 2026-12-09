package com.sonchae.order.controller.specification;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.order.controller.dto.request.OrderListRequest;
import com.sonchae.order.controller.dto.response.OrderSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "주문", description = "주문서 생성·조회 API (인증 필요)")
public interface MyOrderSpecification {

    @Operation(summary = "내 주문 목록 조회 (무한스크롤)",
            description = "최신순으로 내 주문을 반환합니다.\n\n"
                    + "- 상품 전체가 아니라 **대표 상품 하나와 항목 수**만 내려줍니다 "
                    + "(`representativeProductName` + `itemCount`). 전체 상품은 상세 조회에서 봅니다\n"
                    + "- 첫 페이지는 `cursor` 를 비우고, 이후에는 직전 응답의 `nextCursor` 를 그대로 넘깁니다\n"
                    + "- `nextCursor` 가 null 이면 마지막 페이지입니다\n"
                    + "- `payable` 이 false 인 `PENDING` 주문은 만료된 주문서입니다")
    @ApiResponse(responseCode = "200", description = "성공 (주문이 없으면 content = [], nextCursor = null)")
    @ApiResponse(responseCode = "400", description = "cursor 형식 오류 (ORDER400-INVALID_CURSOR) 또는 size 범위 오류",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CursorResponse<OrderSummaryResponse>> getMyOrders(@Parameter(hidden = true) Long userId,
                                                                     OrderListRequest request);
}
