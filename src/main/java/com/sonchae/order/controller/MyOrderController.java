package com.sonchae.order.controller;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.security.LoginUser;
import com.sonchae.order.controller.dto.request.OrderListRequest;
import com.sonchae.order.controller.dto.response.OrderSummaryResponse;
import com.sonchae.order.controller.specification.MyOrderSpecification;
import com.sonchae.order.service.OrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 내 주문 목록. URI 가 /api/users/me/orders 라 OrderController(/api/orders)와 클래스를 나눴다
 * (CLAUDE.md — 내 리소스는 /me). Swagger 태그는 "주문" 으로 같이 묶인다.
 */
@RestController
@RequestMapping("/api/users/me/orders")
@RequiredArgsConstructor
public class MyOrderController implements MyOrderSpecification {

    private final OrderService orderService;

    @GetMapping
    public ResponseEntity<CursorResponse<OrderSummaryResponse>> getMyOrders(
            @LoginUser Long userId,
            @ParameterObject @Valid @ModelAttribute OrderListRequest request) {
        return ResponseEntity.ok(orderService.getMyOrders(userId, request));
    }
}
