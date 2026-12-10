package com.sonchae.payment.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeConfirmResponse;
import com.sonchae.payment.controller.dto.response.ChargeStartResponse;
import com.sonchae.payment.controller.specification.ChargeSpecification;
import com.sonchae.payment.service.ChargeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 잔액 충전. {@code /api/wallet/...} 아래에 두는 것은 결과가 지갑에 남기 때문이고,
 * 처리는 외부 PG 를 아는 {@code payment} 패키지가 맡는다
 * (결제 취소가 {@code /api/orders/...} 를 받는 것과 같은 구조).
 */
@RestController
@RequestMapping("/api/wallet/charges")
@RequiredArgsConstructor
public class ChargeController implements ChargeSpecification {

    private final ChargeService chargeService;

    @Override
    @PostMapping
    public ResponseEntity<ChargeStartResponse> startCharge(@LoginUser Long userId,
                                                           @Valid @RequestBody ChargeStartRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chargeService.start(userId, request));
    }

    /**
     * 확정은 동사형 하위 경로다 — CRUD 로 표현되지 않는 행위이고
     * {@code /api/orders/{orderId}/cancel} 과 같은 모양이다.
     * 리소스 식별자는 우리가 만든 주문번호다 (내부 id 를 노출하지 않는다).
     */
    @Override
    @PostMapping("/{orderId}/confirm")
    public ResponseEntity<ChargeConfirmResponse> confirmCharge(@LoginUser Long userId,
                                                               @PathVariable String orderId,
                                                               @Valid @RequestBody ChargeConfirmRequest request) {
        return ResponseEntity.ok(chargeService.confirm(userId, orderId, request));
    }
}
