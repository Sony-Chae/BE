package com.sonchae.stock.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.stock.controller.dto.request.RestockRequest;
import com.sonchae.stock.controller.dto.response.RestockResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "재고 (관리자)", description = "입고 API. ROLE_ADMIN 필요")
public interface AdminStockSpecification {

    @Operation(summary = "입고", description = """
            상품 재고를 늘립니다. 보낸 수량이 지금 재고에 더해집니다.

            - 재입고 알림을 신청한 회원이 있으면 알림을 보내고, 그 신청은 끝납니다
            - 주문 취소로 재고가 조금 돌아와 있던 상품이어도 기다리던 신청자에게 알립니다""")
    @ApiResponse(responseCode = "201", description = "입고 성공")
    @ApiResponse(responseCode = "400", description = "quantity 범위 오류 (1~100,000)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "403", description = "관리자 권한 없음",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<RestockResponse> restock(@Parameter(description = "상품 id", example = "20602") Long productId,
                                            RestockRequest request);
}
