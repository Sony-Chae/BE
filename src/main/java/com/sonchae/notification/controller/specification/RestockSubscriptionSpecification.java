package com.sonchae.notification.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.notification.controller.dto.response.RestockSubscriptionResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "재입고 알림", description = "품절 상품의 재입고 알림 신청·취소 API")
public interface RestockSubscriptionSpecification {

    @Operation(summary = "재입고 알림 신청 여부", description = "품절 상품 상세에서 버튼 상태를 정할 때 씁니다. 로그인하지 않았으면 항상 false 입니다.")
    @ApiResponse(responseCode = "200", description = "성공")
    ResponseEntity<RestockSubscriptionResponse> getRestockSubscription(
            @Parameter(hidden = true) Long userId, @Parameter(description = "상품 id", example = "20602") Long productId);

    @Operation(summary = "재입고 알림 신청", description = """
            품절 상품이 다시 들어오면 알림을 받습니다.

            - 한 번만 유효합니다. 알림을 받으면 신청이 끝나고, 다시 품절되면 새로 신청합니다
            - 관리자가 입고했을 때만 알립니다. 주문 취소로 재고가 돌아온 경우는 알리지 않습니다""")
    @ApiResponse(responseCode = "201", description = "신청 성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않는 상품 (PRODUCT404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "품절이 아님 (STOCK409-AVAILABLE), 이미 신청함 (STOCK409-RESTOCK_ALREADY_SUBSCRIBED), "
            + "알림을 꺼 둠 (NOTIFICATION409-DISABLED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<RestockSubscriptionResponse> subscribeRestock(
            @Parameter(hidden = true) Long userId, @Parameter(description = "상품 id", example = "20602") Long productId);

    @Operation(summary = "재입고 알림 신청 취소", description = "신청하지 않은 상품이어도 성공입니다.")
    @ApiResponse(responseCode = "204", description = "성공")
    @ApiResponse(responseCode = "401", description = "로그인 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<Void> unsubscribeRestock(
            @Parameter(hidden = true) Long userId, @Parameter(description = "상품 id", example = "20602") Long productId);
}
