package com.sonchae.cart.controller.specification;

import com.sonchae.cart.controller.dto.request.CartItemAddRequest;
import com.sonchae.cart.controller.dto.request.CartItemQuantityRequest;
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
            description = "상품을 장바구니에 담고 **갱신된 장바구니 전체**를 반환합니다. "
                    + "담기 후 헤더 배지(itemCount)·합계를 바로 갱신할 수 있어 조회를 다시 호출할 필요가 없습니다.\n\n"
                    + "- **이미 담은 상품이면 기존 수량에 더해집니다** (증감이 아니라 누적)\n"
                    + "- **요청 수량**이 현재 재고를 넘으면 409. 이미 담은 수량은 더하지 않습니다 "
                    + "(재고 3개에 2개씩 두 번 담으면 둘 다 성공하고 장바구니가 4개가 됩니다 → stockStatus=INSUFFICIENT)\n"
                    + "- 재고를 선점하지 않습니다. 담은 뒤 재고가 줄면 주문서·결제 단계에서 거절됩니다\n\n"
                    + "201 이 아니라 200 입니다. 같은 상품을 다시 담으면 새 항목이 생기지 않고 수량만 바뀌므로 "
                    + "'리소스 생성' 이 아니라 '장바구니를 갱신하는 행위' 로 분류했습니다.")
    @ApiResponse(responseCode = "200", description = "담기 성공 (갱신된 장바구니 전체)")
    @ApiResponse(responseCode = "400", description = "요청 값 오류 (productId 누락, quantity < 1)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartResponse> addCartItem(@Parameter(hidden = true) Long userId,
                                             CartItemAddRequest request);

    @Operation(summary = "장바구니 조회",
            description = "내 장바구니 전체를 반환합니다. 상품명·가격·재고는 현재 값이고, 합계는 상품 금액만입니다 "
                    + "(배송비·쿠폰 할인은 주문서에서 계산).\n\n"
                    + "- 할인 상품은 unitPrice 가 할인가입니다. price(정가)·discountRate·discountedPrice 를 같이 내려줍니다\n"
                    + "- 상품 할인은 3일마다 바뀌므로, 담아 둔 상품의 가격도 조회 시점 기준으로 바뀔 수 있습니다\n"
                    + "- stockStatus 가 SOLD_OUT · INSUFFICIENT 인 항목이 있으면 그대로 주문할 수 없습니다\n"
                    + "- stockStatus 는 저장값이 아니라 (현재 재고, 담은 수량)으로 조회할 때마다 계산합니다. "
                    + "표시용이며 최종 판정은 결제 시점에 합니다")
    @ApiResponse(responseCode = "200", description = "성공 (빈 장바구니도 200, items = [])")
    ResponseEntity<CartResponse> getCart(@Parameter(hidden = true) Long userId);

    @Operation(summary = "장바구니 수량 변경",
            description = "수량을 **최종값으로** 바꾸고 갱신된 장바구니 전체를 반환합니다 (증감이 아닙니다). "
                    + "비우려면 삭제 API 를 쓰세요.")
    @ApiResponse(responseCode = "200", description = "변경 성공 (갱신된 장바구니 전체)")
    @ApiResponse(responseCode = "400", description = "요청 값 오류 (quantity < 1)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "장바구니에 없는 항목 (CART404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "재고 부족 (STOCK409-OUT_OF_STOCK)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<CartResponse> changeCartItemQuantity(
            @Parameter(hidden = true) Long userId,
            @Parameter(description = "장바구니 항목 id", example = "1") Long cartItemId,
            CartItemQuantityRequest request);

    @Operation(summary = "장바구니 상품 삭제",
            description = "담기·수량 변경과 달리 body 가 없습니다 (204). 삭제는 \"없어졌다\" 가 결과의 전부이고, "
                    + "삭제 버튼은 이미 장바구니 목록을 띄운 화면에 있어 프론트가 그 행만 지우면 됩니다.")
    @ApiResponse(responseCode = "204", description = "삭제 성공 (body 없음)")
    @ApiResponse(responseCode = "404", description = "장바구니에 없는 항목 (CART404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> removeCartItem(@Parameter(hidden = true) Long userId,
                                        @Parameter(description = "장바구니 항목 id", example = "1") Long cartItemId);
}
