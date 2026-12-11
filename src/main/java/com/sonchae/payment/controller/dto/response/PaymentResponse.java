package com.sonchae.payment.controller.dto.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * 결제 결과. <b>수단에 따라 채워지는 필드가 다르다</b> — null 인 필드는 JSON 에서 빠진다.
 *
 * <pre>
 * 잔액 결제            status=PAID   + balanceAfter
 * 토스 결제 시작        status=READY  + pgOrderId · orderName      결제창을 띄울 정보
 * 토스 결제 확정        status=PAID                                 잔액을 거치지 않는다
 * </pre>
 *
 * <p>{@code POST /payments} 가 수단에 따라 "완료" 또는 "시작" 을 돌려준다 —
 * 외부 승인이 끼면 한 요청으로 끝낼 수 없기 때문이다. 그래서 이 엔드포인트의 의미는
 * "결제를 완료한다" 가 아니라 <b>"결제 시도를 만든다"</b> 다.
 *
 * @param balanceAfter 잔액 결제만. 토스는 잔액을 거치지 않아 null
 * @param pgOrderId    토스 결제 시작만. 우리가 만든 주문번호(UUID v4)를 결제창에 넘긴다
 * @param orderName    토스 결제 시작만. 토스 대시보드·영수증에 남는 문구
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@Schema(description = "결제 결과")
public record PaymentResponse(

        @Schema(description = "결제 시도 id", example = "1") Long paymentId,
        @Schema(example = "1") Long orderId,
        @Schema(example = "WALLET") PaymentMethod method,
        @Schema(example = "PAID") PaymentStatus status,

        @Schema(description = "결제 금액. 주문서가 확정한 금액이다", example = "13240") int amount,
        @Schema(description = "결제 후 잔액 (잔액 결제만)", example = "6760") Integer balanceAfter,
        @Schema(description = "PG 주문번호 (토스 결제 시작만)",
                example = "a3f1c8e2-1b4d-4c7a-9f10-2e5b8c7d0a31") String pgOrderId,
        @Schema(description = "결제창에 표시할 주문명 (토스 결제 시작만)", example = "주문 결제") String orderName
) {

    /** 토스 대시보드에 일관된 문구가 남도록 서버가 정한다 */
    private static final String ORDER_NAME = "주문 결제";

    /** 잔액 결제 완료 */
    public static PaymentResponse paid(Long paymentId, Long orderId, PaymentMethod method,
                                       int amount, int balanceAfter) {
        return new PaymentResponse(paymentId, orderId, method, PaymentStatus.PAID,
                amount, balanceAfter, null, null);
    }

    /** 토스 결제 시작 — 아직 돈이 움직이지 않았다. 프론트가 결제창을 띄운다 */
    public static PaymentResponse pgStarted(Long paymentId, Long orderId, int amount, String pgOrderId) {
        return new PaymentResponse(paymentId, orderId, PaymentMethod.TOSS, PaymentStatus.READY,
                amount, null, pgOrderId, ORDER_NAME);
    }

    /** 토스 결제 확정 — 잔액을 거치지 않으므로 balanceAfter 가 없다 */
    public static PaymentResponse pgPaid(Long paymentId, Long orderId, int amount) {
        return new PaymentResponse(paymentId, orderId, PaymentMethod.TOSS, PaymentStatus.PAID,
                amount, null, null, null);
    }
}
