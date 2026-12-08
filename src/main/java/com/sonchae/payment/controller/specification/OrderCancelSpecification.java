package com.sonchae.payment.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.payment.controller.dto.response.OrderCancelResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "결제", description = "주문 결제 API (인증 필요)")
public interface OrderCancelSpecification {

    @Operation(summary = "주문 취소",
            description = "주문을 취소합니다. **결제 상태에 따라 서버가 분기하므로 호출은 하나입니다.**\n\n"
                    + "| 주문 상태 | 동작 | 응답 |\n"
                    + "|---|---|---|\n"
                    + "| `PENDING` | 상태만 변경 (되돌릴 자원이 없다) | `refunded: false` |\n"
                    + "| `PAID` | 잔액·재고 복구 + 환불 기록 | `refunded: true` + 금액·잔액 |\n"
                    + "| 그 외 | 거절 | 409 |\n\n"
                    + "- 만료된 주문서(`PENDING` + `payable=false`)도 취소할 수 있습니다\n"
                    + "- 환불 금액은 **결제할 때 실제로 받은 금액**입니다. 금액을 보내지 않습니다\n"
                    + "- **결제 기록을 지우지 않습니다.** 변동 내역에 `PAYMENT`(-) 와 `REFUND`(+) 두 줄이 남습니다\n"
                    + "- 동시에 여러 번 호출해도 한 번만 처리됩니다 (두 번째는 409)\n"
                    + "- 장바구니는 복구하지 않습니다. 필요하면 다시 담아주세요\n"
                    + "- 토스 바로결제 환불은 외부 취소 호출이 필요해 아직 지원하지 않습니다 (400)")
    @ApiResponse(responseCode = "200", description = "취소 성공")
    @ApiResponse(responseCode = "400", description = "잔액 결제가 아님 (PAYMENT400-UNSUPPORTED_REFUND_METHOD)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "이미 취소·만료된 주문 (ORDER409-NOT_CANCELABLE) · "
            + "동시 요청에서 밀린 경우 (PAYMENT409-ORDER_NOT_REFUNDABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<OrderCancelResponse> cancel(@Parameter(hidden = true) Long userId,
                                               @Parameter(description = "주문 id", example = "19") Long orderId);
}
