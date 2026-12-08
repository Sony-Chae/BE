package com.sonchae.payment.controller.dto.request;

import com.sonchae.payment.constants.PaymentMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * 결제 요청. 금액을 받지 않는다 — 주문서가 확정한 total_amount 를 그대로 쓴다.
 *
 * <p>clearCartItemIds 는 "장바구니에서 이 항목들을 치워달라" 는 <b>클라이언트의 의도</b>다.
 * 주문 상품(product_id)으로 추측하면, 바로구매한 상품이 우연히 장바구니에 있을 때
 * 의도치 않게 지워진다.
 */
@Schema(description = "결제 요청")
public record PaymentRequest(

        @Schema(description = "결제 수단. 현재는 WALLET 만 지원", example = "WALLET")
        @NotNull(message = "결제 수단은 필수입니다.")
        PaymentMethod method,

        @Schema(description = "결제 후 비울 장바구니 항목 id. 장바구니에서 주문했을 때만 보낸다. "
                + "바로구매면 생략한다", example = "[3, 7]")
        List<Long> clearCartItemIds
) {
}
