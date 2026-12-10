package com.sonchae.payment.controller.specification;

import com.sonchae.global.payload.code.ReasonDTO;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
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
            - 프론트 클라이언트 키는 서버 시크릿 키와 짝이어야 한다 (test_gck_ ↔ test_gsk_).
            """)
    @ApiResponse(responseCode = "201", description = "거래 기록 완료. 결제창을 띄울 수 있다")
    @ApiResponse(responseCode = "400", description = "충전 금액이 1,000원 미만 (COMMON400-BAD_REQUEST)",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    @ApiResponse(responseCode = "401", description = "인증 필요",
            content = @Content(schema = @Schema(implementation = ReasonDTO.class)))
    ResponseEntity<ChargeStartResponse> startCharge(
            @Parameter(hidden = true) Long userId,
            ChargeStartRequest request);
}
