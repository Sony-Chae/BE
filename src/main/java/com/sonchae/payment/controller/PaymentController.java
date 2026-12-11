package com.sonchae.payment.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import com.sonchae.payment.controller.specification.PaymentSpecification;
import com.sonchae.payment.service.PaymentService;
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
 * 결제는 주문의 하위 컬렉션이다 — order_payment 가 order_id FK 로 주문에 매달리고
 * 주문 1건에 시도가 여러 건 쌓인다. 수단은 body 에 둬서 토스를 추가할 때 URI 가 안 바뀐다.
 *
 * <p>URI 는 /api/orders/... 로 시작하지만 돌려주는 것이 결제이므로 payment 패키지다.
 */
@RestController
@RequestMapping("/api/orders/{orderId}/payments")
@RequiredArgsConstructor
public class PaymentController implements PaymentSpecification {

    private final PaymentService paymentService;

    @PostMapping
    public ResponseEntity<PaymentResponse> pay(@LoginUser Long userId,
                                               @PathVariable Long orderId,
                                               @Valid @RequestBody PaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(paymentService.pay(userId, orderId, request));
    }

    /**
     * 토스 결제 확정. 동사형 하위 경로다 — CRUD 로 표현되지 않는 행위이고
     * {@code /charges/{orderId}/confirm} 과 같은 모양이다.
     *
     * <p>잔액 결제에는 이 단계가 없다 (시작=완료).
     */
    @Override
    @PostMapping("/confirm")
    public ResponseEntity<PaymentResponse> confirmPgPayment(@LoginUser Long userId,
                                                            @PathVariable Long orderId,
                                                            @Valid @RequestBody ChargeConfirmRequest request) {
        return ResponseEntity.ok(paymentService.confirmPg(userId, orderId, request));
    }
}
