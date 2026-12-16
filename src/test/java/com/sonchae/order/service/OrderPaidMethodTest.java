package com.sonchae.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.service.OrderCancelService;
import com.sonchae.payment.service.PaymentService;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 주문 상세가 <b>무엇으로 결제했는지</b>를 알려 주는지 본다.
 *
 * <p>화면이 취소 안내를 수단마다 다르게 해야 한다 — 잔액은 바로 돌아오고,
 * 토스는 카드사가 환급 시점을 정한다. 수단을 모르면 "결제한 수단으로" 라고 뭉뚱그릴 수밖에 없다.
 *
 * <p>실패한 결제 시도(READY·FAILED)는 수단으로 치지 않는다. 돈이 오간 시도만 남긴다.
 */
@SpringBootTest
@DisplayName("주문 상세의 결제 수단")
class OrderPaidMethodTest {

    @Autowired OrderService orderService;
    @Autowired PaymentService paymentService;
    @Autowired OrderCancelService orderCancelService;
    @Autowired JdbcTemplate jdbc;

    private Long userId;
    private Long productId;

    @BeforeEach
    void setUp() {
        userId = createUser();
        productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id WHERE s.quantity > 10 "
                        + "ORDER BY p.id LIMIT 1", Long.class);
        jdbc.update("INSERT INTO wallet (user_id, balance) VALUES (?, 1000000)", userId);
    }

    private Long order() {
        return orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
    }

    @Test
    @DisplayName("결제 전에는 수단이 없다")
    void 결제_전() {
        assertThat(orderService.getOrder(userId, order()).paidMethod()).isNull();
    }

    @Test
    @DisplayName("잔액으로 결제하면 WALLET")
    void 잔액_결제() {
        Long orderId = order();
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.WALLET, null));

        assertThat(orderService.getOrder(userId, orderId).paidMethod()).isEqualTo(PaymentMethod.WALLET);
    }

    @Test
    @DisplayName("취소해도 무엇으로 결제했었는지는 남는다 — 환불 안내 문구가 수단마다 다르다")
    void 취소_후에도_남는다() {
        Long orderId = order();
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.WALLET, null));
        orderCancelService.cancel(userId, orderId);

        assertThat(orderService.getOrder(userId, orderId).paidMethod()).isEqualTo(PaymentMethod.WALLET);
    }

    @Test
    @DisplayName("시작만 하고 끝나지 않은 시도(READY)는 수단으로 치지 않는다")
    void 미완료_시도는_제외() {
        Long orderId = order();
        paymentService.pay(userId, orderId, new PaymentRequest(PaymentMethod.TOSS, null));   // 승인 전

        assertThat(orderService.getOrder(userId, orderId).paidMethod()).isNull();
    }

    private Long createUser() {
        String providerId = "test-" + UUID.randomUUID();
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, ?)", providerId, providerId);
        return jdbc.queryForObject("SELECT id FROM users WHERE provider_id = ?", Long.class, providerId);
    }
}
