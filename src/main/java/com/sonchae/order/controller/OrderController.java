package com.sonchae.order.controller;

import com.sonchae.global.security.LoginUser;
import com.sonchae.order.controller.dto.request.OrderCouponApplyRequest;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.response.OrderCouponsResponse;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.controller.specification.OrderSpecification;
import com.sonchae.order.service.OrderCouponService;
import com.sonchae.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController implements OrderSpecification {

    private final OrderService orderService;
    private final OrderCouponService orderCouponService;

    @PostMapping
    public ResponseEntity<OrderResponse> createOrder(@LoginUser Long userId,
                                                     @Valid @RequestBody OrderCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(userId, request));
    }

    @GetMapping("/{orderId}")
    public ResponseEntity<OrderResponse> getOrder(@LoginUser Long userId, @PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrder(userId, orderId));
    }

    @GetMapping("/{orderId}/coupons")
    public ResponseEntity<OrderCouponsResponse> getOrderCoupons(@LoginUser Long userId, @PathVariable Long orderId) {
        return ResponseEntity.ok(orderCouponService.getCoupons(userId, orderId));
    }

    @PutMapping("/{orderId}/coupons")
    public ResponseEntity<OrderResponse> applyOrderCoupons(@LoginUser Long userId, @PathVariable Long orderId,
                                                           @Valid @RequestBody OrderCouponApplyRequest request) {
        return ResponseEntity.ok(orderCouponService.apply(userId, orderId, request));
    }
}
