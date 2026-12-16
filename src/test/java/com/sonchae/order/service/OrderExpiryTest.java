package com.sonchae.order.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderItemRequest;
import com.sonchae.order.controller.dto.response.OrderResponse;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 주문서 만료를 <b>DB 가 센다</b>는 것을 확인한다.
 *
 * <p>화면 카운트다운은 기기 시계를 쓸 수 없다 — 틀린 시계로 "아직 남았다" 를 보여주면
 * 결제가 거절되고 사용자는 이유를 모른다. 그래서 남은 초를 응답에 담고,
 * {@code payable} 과 <b>같은 쿼리·같은 시계</b>로 계산해 둘이 어긋나지 않게 한다.
 */
@SpringBootTest
@DisplayName("주문서 만료까지 남은 초")
class OrderExpiryTest {

    private static final int EXPIRE_MINUTES = 10;

    @Autowired OrderService orderService;
    @Autowired JdbcTemplate jdbc;

    private Long userId;
    private Long orderId;

    @BeforeEach
    void setUp() {
        userId = createUser();
        Long productId = jdbc.queryForObject(
                "SELECT p.id FROM product p JOIN stock s ON s.product_id = p.id WHERE s.quantity > 0 "
                        + "ORDER BY p.id LIMIT 1", Long.class);
        orderId = orderService.create(userId,
                new OrderCreateRequest(List.of(new OrderItemRequest(productId, 1)))).orderId();
    }

    @Test
    @DisplayName("새 주문서는 남은 초가 만료 시간 안에 들어오고 결제할 수 있다")
    void 새_주문서() {
        OrderResponse order = orderService.getOrder(userId, orderId);

        assertThat(order.payable()).isTrue();
        // 초 미만은 버리므로 정확히 600 이 아닐 수 있다. 상한만 고정하고 하한은 "아직 남았다" 로 본다
        assertThat(order.secondsUntilExpire())
                .isPositive()
                .isLessThanOrEqualTo(EXPIRE_MINUTES * 60);
    }

    @Test
    @DisplayName("만료된 주문서는 0 — payable 과 같은 시계로 판정해 둘이 어긋나지 않는다")
    void 만료된_주문서() {
        jdbc.update("UPDATE orders SET expires_at = ? WHERE id = ?",
                LocalDateTime.now().minusSeconds(1), orderId);

        OrderResponse order = orderService.getOrder(userId, orderId);

        assertThat(order.payable()).isFalse();
        assertThat(order.secondsUntilExpire()).isZero();
    }

    @Test
    @DisplayName("결제된 주문은 유효시각이 남아 있어도 0 — 셀 이유가 없다")
    void 결제된_주문() {
        // 결제 흐름은 PaymentTest 들이 본다. 여기서는 조회 쿼리만 검증한다
        jdbc.update("UPDATE orders SET status = 'PAID', paid_at = NOW(6) WHERE id = ?", orderId);

        OrderResponse order = orderService.getOrder(userId, orderId);

        assertThat(order.payable()).isFalse();
        assertThat(order.secondsUntilExpire()).isZero();
        assertThat(order.expiresAt()).isNotNull();      // 기록은 남는다
    }

    /** 테스트 전용 사용자. 주문·지갑이 user_id 로 걸려 있어 공유하면 다른 테스트와 섞인다 */
    private Long createUser() {
        String providerId = "test-" + UUID.randomUUID();
        jdbc.update("INSERT INTO users (provider, provider_id, nickname) VALUES ('DUMMY', ?, ?)",
                providerId, providerId);
        return jdbc.queryForObject("SELECT id FROM users WHERE provider_id = ?", Long.class, providerId);
    }
}
