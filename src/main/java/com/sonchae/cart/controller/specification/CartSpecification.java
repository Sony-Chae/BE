package com.sonchae.cart.controller.specification;

import com.sonchae.cart.controller.dto.request.CartItemAddRequest;
import com.sonchae.cart.controller.dto.request.CartItemQuantityRequest;
import com.sonchae.cart.controller.dto.response.CartItemResponse;
import com.sonchae.cart.controller.dto.response.CartResponse;
import com.sonchae.global.payload.code.ReasonDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "장바구니", description = "장바구니 담기·조회·수량 변경·삭제 API (인증 필요)")
public interface CartSpecification {

    @Operation(summary = "장바구니 담기",
            description = "상품을 장바구니에 담습니다. **이미 담은 상품이면 기존 수량에 더해집니다.**\n\n"
                    + "- 담은 수량 + 요청 수량이 현재 재고를 넘으면 409\n"
                    + "- 재고를 선점하지 않습니다. 담은 뒤 재고가 줄면 주문서·결제 단계에서 거절됩니다")
    @ApiResponse(responseCode = "201", description = "담기 성공 (Location 헤더에 항목 URI)")
    @ApiResponse(responseCode = "400", description = "요청 값 오류 (productId 누락, quantity < 1)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartItemResponse> addCartItem(@Parameter(hidden = true) Long userId,
                                                 CartItemAddRequest request);

    @Operation(summary = "장바구니 조회",
            description = "내 장바구니 전체를 반환합니다. 상품명·단가·재고는 현재 값이고, 합계는 상품 금액만입니다 "
                    + "(배송비·쿠폰 할인은 주문서에서 계산).\n\n"
                    + "- outOfStock = true 인 항목이 있으면 그대로 주문할 수 없습니다")
    @ApiResponse(responseCode = "200", description = "성공 (빈 장바구니도 200, items = [])")
    ResponseEntity<CartResponse> getCart(@Parameter(hidden = true) Long userId);

    @Operation(summary = "장바구니 수량 변경",
            description = "수량을 **최종값으로** 바꿉니다 (증감이 아닙니다). 비우려면 삭제 API 를 쓰세요.")
    @ApiResponse(responseCode = "200", description = "변경 성공")
    @ApiResponse(responseCode = "400", description = "요청 값 오류 (quantity < 1)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "장바구니에 없는 항목 (CART404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartItemResponse> changeCartItemQuantity(
            @Parameter(hidden = true) Long userId,
            @Parameter(description = "장바구니 항목 id", example = "1") Long cartItemId,
            CartItemQuantityRequest request);

    @Operation(summary = "장바구니 상품 삭제")
    @ApiResponse(responseCode = "204", description = "삭제 성공")
    @ApiResponse(responseCode = "404", description = "장바구니에 없는 항목 (CART404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> removeCartItem(@Parameter(hidden = true) Long userId,
                                        @Parameter(description = "장바구니 항목 id", example = "1") Long cartItemId);
}
