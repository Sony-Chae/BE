package com.sonchae.payment.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeConfirmResponse;
import com.sonchae.payment.controller.dto.response.ChargeStartResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "잔액 충전", description = "토스 결제로 지갑 잔액을 채운다")
public interface ChargeSpecification {

    @Operation(summary = "충전 시작", description = """
            결제창을 띄우기 전에 거래를 서버에 먼저 기록하고 주문번호(orderId)를 발급한다.
            프론트는 응답의 orderId·amount·orderName 으로 토스 결제창을 띄운다.

            - orderId 는 서버가 만든다 (UUID v4). 클라이언트가 보내지 않는다.
            - 금액도 서버가 저장한 값이 진실이다. 승인 요청에는 이 값을 쓴다.
            - 결제창을 띄우지 않고 버려진 시도는 대사 배치가 만료 처리한다.
            - V2 SDK 는 금액을 객체로 받는다: { value: amount, currency: "KRW" }
            - 프론트 클라이언트 키는 서버 시크릿 키와 짝이어야 한다 (test_ck_ ↔ test_sk_).
            - 금액은 10,000원 단위다 (최소 10,000원). 주문 부족분은 화면이 만원 단위로 올려 보낸다.
            """)
    @ApiResponse(responseCode = "201", description = "거래 기록 완료. 결제창을 띄울 수 있다")
    @ApiResponse(responseCode = "400", description = "충전 금액이 10,000원 미만이거나 10,000원 단위가 아님 (COMMON400-BAD_REQUEST)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ChargeStartResponse> startCharge(
            @Parameter(hidden = true) Long userId,
            ChargeStartRequest request);

    @Operation(summary = "충전 확정", description = """
            결제창 인증 후 받은 paymentKey 로 승인을 요청하고 잔액에 반영한다.

            - amount 는 검증용이다. 승인 요청에는 서버가 저장한 금액을 보낸다.
            - 이미 반영된 충전을 다시 확정해도 200 + 현재 잔액을 돌려준다 (멱등).
              사용자가 successUrl 에서 새로고침하면 이 요청이 또 오기 때문이다.
            - 승인 결과를 알 수 없는 실패(통신 오류·5xx)는 503 이다. 성공도 실패도 아니며,
              대사 배치가 토스에 조회해 확정한다. 이때 재시도하면 409 가 온다.
            """)
    @ApiResponse(responseCode = "200", description = "충전 완료 (또는 이미 완료된 충전)")
    @ApiResponse(responseCode = "400", description = """
            결제 거절 (CHARGE400-DECLINED). details 에 토스 거절 코드가 담긴다
            / 요청 값 누락 (COMMON400-BAD_REQUEST)""",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "404", description = "충전 정보 없음 또는 타인의 충전 (CHARGE404-NOT_FOUND)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "409", description = """
            금액 불일치 (CHARGE409-AMOUNT_MISMATCH)
            / 진행할 수 없는 충전 (CHARGE409-NOT_CONFIRMABLE)""",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "503", description = "승인 결과 미확정 (PAYMENT503-PG_UNAVAILABLE)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ChargeConfirmResponse> confirmCharge(
            @Parameter(hidden = true) Long userId,
            String orderId,
            ChargeConfirmRequest request);
}
