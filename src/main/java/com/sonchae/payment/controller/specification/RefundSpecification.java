package com.sonchae.payment.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.payment.controller.dto.response.RefundResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "결제", description = "주문 결제 API (인증 필요)")
public interface RefundSpecification {

    @Operation(summary = "주문 환불",
            description = "결제된 주문을 환불하고 잔액·재고를 복구합니다. 현재는 **잔액 결제만** 환불됩니다.\n\n"
                    + "- 금액을 보내지 않습니다. **결제할 때 실제로 받은 금액**을 돌려줍니다\n"
                    + "- `PAID` 인 주문만 환불됩니다. 결제 전 주문서는 `POST /api/orders/{orderId}/cancel` 로 취소하세요\n"
                    + "- **결제 기록을 지우지 않습니다.** 변동 내역에 `PAYMENT`(-) 와 `REFUND`(+) 두 줄이 남습니다\n"
                    + "- 동시에 여러 번 호출해도 한 번만 환불됩니다 (두 번째는 409)\n"
                    + "- 장바구니는 복구하지 않습니다. 필요하면 다시 담아주세요\n"
                    + "- 토스 바로결제 환불은 외부 취소 호출이 필요해 아직 지원하지 않습니다 (400)")
    @ApiResponse(responseCode = "200", description = "환불 성공 (환불 금액 + 복구 후 잔액)")
    @ApiResponse(responseCode = "400", description = "잔액 결제가 아님 (PAYMENT400-UNSUPPORTED_REFUND_METHOD)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "결제되지 않았거나 이미 환불됨 "
            + "(PAYMENT409-ORDER_NOT_REFUNDABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<RefundResponse> refund(@Parameter(hidden = true) Long userId,
                                          @Parameter(description = "주문 id", example = "19") Long orderId);
}
