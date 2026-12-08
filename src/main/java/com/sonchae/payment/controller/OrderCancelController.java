package com.sonchae.payment.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.payment.controller.dto.response.OrderCancelResponse;
import com.sonchae.payment.controller.specification.OrderCancelSpecification;
import com.sonchae.payment.service.OrderCancelService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 주문 취소. URI 는 /api/orders/... 지만 <b>payment 패키지</b>에 둔다 —
 * 취소는 결제 상태를 보고 분기하므로 결제를 아는 쪽이 처리해야 하고,
 * order 패키지에 두면 {@code order → payment} 의존이 생겨 순환이 된다.
 *
 * <p>환불은 엔드포인트가 아니라 수단이다. 취소가 그것을 호출한다.
 * 부분 환불·보상 환불이 생기면 같은 수단을 쓰는 엔드포인트를 추가한다.
 */
@RestController
@RequestMapping("/api/orders/{orderId}/cancel")
@RequiredArgsConstructor
public class OrderCancelController implements OrderCancelSpecification {

    private final OrderCancelService orderCancelService;

    @PostMapping
    public ResponseEntity<OrderCancelResponse> cancel(@LoginUser Long userId, @PathVariable Long orderId) {
        return ResponseEntity.ok(orderCancelService.cancel(userId, orderId));
    }
}
