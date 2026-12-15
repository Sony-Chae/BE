package com.sonchae.payment.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "결제", description = "주문 결제 API (인증 필요)")
public interface PaymentSpecification {

    @Operation(summary = "주문 결제",
            description = "주문서에 결제 시도를 만들고 실행합니다. 현재는 잔액 결제(`WALLET`)만 지원합니다.\n\n"
                    + "- **금액을 보내지 않습니다.** 주문서가 확정한 금액으로 결제합니다 (결제는 재계산하지 않습니다)\n"
                    + "- 결제 가능 조건: 주문이 `PENDING` 이고 유효시간이 지나지 않았을 때\n"
                    + "- `clearCartItemIds` 는 **장바구니에서 주문했을 때만** 보냅니다. "
                    + "바로구매면 생략하세요 — 보내지 않으면 장바구니를 건드리지 않습니다\n"
                    + "- 장바구니 정리는 결제와 **별도 트랜잭션**입니다. 정리가 실패해도 결제는 유효하고 "
                    + "응답은 성공입니다\n"
                    + "- 실패한 시도도 서버에 기록됩니다 (재시도 추적용)")
    @ApiResponse(responseCode = "201", description = "결제 성공 (결제 결과 + 차감 후 잔액)")
    @ApiResponse(responseCode = "400", description = "지원하지 않는 결제 수단 (PAYMENT400-UNSUPPORTED_METHOD)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "존재하지 않거나 내 주문이 아님 (ORDER404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = "결제할 수 없는 주문 (PAYMENT409-ORDER_NOT_PAYABLE) · "
            + "잔액 부족 (WALLET409-INSUFFICIENT_BALANCE) · 재고 부족 (STOCK409-OUT_OF_STOCK) · "
            + "주문서에 고른 쿠폰을 다른 주문에서 이미 사용 (COUPON409-ALREADY_USED)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<PaymentResponse> pay(@Parameter(hidden = true) Long userId,
                                        @Parameter(description = "주문 id", example = "1") Long orderId,
                                        PaymentRequest request);

    @Operation(summary = "토스 결제 확정", description = """
            결제창 인증 후 받은 paymentKey 로 승인을 요청하고 주문을 확정한다. 잔액 결제에는 없는 단계다.

            - amount 는 검증용이다. 승인 요청에는 서버가 저장한 금액을 보낸다.
            - 재고는 결제 시작 때 이미 점유됐다. 확정에서는 재고를 건드리지 않는다.
            - 승인이 확정 거절되면 점유한 재고를 풀어준다.
            - 승인 결과를 알 수 없는 실패(통신 오류·5xx)는 503 이고 **재고를 풀지 않는다** —
              승인됐을 가능성이 있는데 풀면 이중 판매가 된다. 대사 배치가 확정한다.
            - 이미 결제된 주문을 다시 확정해도 200 을 돌려준다 (멱등).
            """)
    @ApiResponse(responseCode = "200", description = "결제 완료 (또는 이미 완료된 결제)")
    @ApiResponse(responseCode = "400", description = "결제 거절 (CHARGE400-DECLINED). details 에 토스 거절 코드",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "결제 시도 없음 또는 타인의 주문 (CHARGE404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = """
            금액 불일치 (CHARGE409-AMOUNT_MISMATCH) / 진행할 수 없음 (CHARGE409-NOT_CONFIRMABLE)""",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "승인 결과 미확정 (PAYMENT503-PG_UNAVAILABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<PaymentResponse> confirmPgPayment(
            @Parameter(hidden = true) Long userId,
            Long orderId,
            ChargeConfirmRequest request);
}
