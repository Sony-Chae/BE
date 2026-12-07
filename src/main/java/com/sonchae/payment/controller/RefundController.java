package com.sonchae.payment.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.payment.controller.dto.response.RefundResponse;
import com.sonchae.payment.controller.specification.RefundSpecification;
import com.sonchae.payment.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 환불은 주문의 하위 리소스다. URI 는 /api/orders/... 로 시작하지만 돌려주는 것이 환불이므로
 * payment 패키지에 둔다 (결제와 같은 기준).
 *
 * <p>결제 전 주문서 취소(POST /api/orders/{orderId}/cancel)는 orders.status 만 바꾸므로
 * order 도메인이 처리한다 — 돈도 재고도 건드리지 않아 결제가 알 필요가 없다.
 */
@RestController
@RequestMapping("/api/orders/{orderId}/refunds")
@RequiredArgsConstructor
public class RefundController implements RefundSpecification {

    private final RefundService refundService;

    @PostMapping
    public ResponseEntity<RefundResponse> refund(@LoginUser Long userId, @PathVariable Long orderId) {
        return ResponseEntity.ok(refundService.refund(userId, orderId));
    }
}
