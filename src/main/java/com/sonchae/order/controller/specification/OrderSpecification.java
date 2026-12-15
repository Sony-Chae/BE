package com.sonchae.order.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.response.OrderCouponsResponse;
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

    @Operation(summary = "주문서에서 쓸 수 있는 쿠폰 조회",
            description = "주문서에 대상 상품이 있는 내 쿠폰과 예상 할인 금액을 할인이 큰 순으로 반환합니다.\n\n"
                    + "- 카테고리 쿠폰: 그 대분류 상품 합계가 10,000원 이상이면 3,000원 할인\n"
                    + "- 특별 쿠폰: 전체 상품 합계가 30,000원 이상이면 5,000원 할인\n"
                    + "- 합계는 상품 할인이 반영된 판매가 × 수량 기준이고 배송비는 빼고 셉니다\n"
                    + "- 최소 금액에 못 미치는 쿠폰도 applicable=false 로 나옵니다. \"N원 더 담으면 할인\" 을 보여줄 때 씁니다")
    @ApiResponse(responseCode = "200", description = "성공. 대상 쿠폰이 없으면 coupons 가 빈 배열")
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "결제·취소·만료된 주문서 (PAYMENT409-ORDER_NOT_PAYABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderCouponsResponse> getOrderCoupons(@Parameter(hidden = true) Long userId,
                                                         @Parameter(description = "주문 id", example = "1") Long orderId);

    @Operation(summary = "주문서에 쿠폰 적용",
            description = "쿠폰을 보낸 목록으로 통째로 바꾸고, 금액이 다시 계산된 주문서를 반환합니다.\n\n"
                    + "- 카테고리당 1장이고, 카테고리가 다르면 한 주문에 여러 장 쓸 수 있습니다\n"
                    + "- 전체 상품 쿠폰(특별 쿠폰)은 다른 쿠폰과 함께 쓸 수 없습니다\n"
                    + "- 할인 금액은 대상 상품에 금액 비율로 나눠 items[].discountAmount 에 담깁니다\n"
                    + "- 빈 배열을 보내면 쿠폰을 모두 뺍니다\n"
                    + "- 이때는 금액만 확정하고, 쿠폰은 **결제할 때** 사용 처리됩니다\n"
                    + "- 결제가 진행 중이면 바꿀 수 없습니다. 토스 결제창을 닫았다면 주문을 취소하고 새로 만드세요")
    @ApiResponse(responseCode = "200", description = "성공 (금액이 바뀐 주문서 전체)")
    @ApiResponse(responseCode = "400", description = "카테고리당 2장 또는 전체 쿠폰과 중복 (ORDER400-COUPON_OVERLAP), "
            + "같은 쿠폰 중복 (ORDER400-DUPLICATE_COUPON), 대상 상품 없음 (COUPON400-NOT_APPLICABLE), "
            + "최소 금액 미달 (COUPON400-MIN_AMOUNT_NOT_MET)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "주문 없음 (ORDER404-NOT_FOUND), 없거나 내 쿠폰이 아님 (COUPON404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "이미 쓴 쿠폰 (COUPON409-ALREADY_USED), 사용 기한 지남 (COUPON409-USAGE_EXPIRED), "
            + "결제 진행 중 (ORDER409-PAYMENT_IN_PROGRESS), 결제·취소·만료된 주문서 (PAYMENT409-ORDER_NOT_PAYABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderResponse> applyOrderCoupons(@Parameter(hidden = true) Long userId,
                                                    @Parameter(description = "주문 id", example = "1") Long orderId,
                                                    OrderCouponApplyRequest request);
}
