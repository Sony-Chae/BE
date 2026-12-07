package com.sonchae.payment.service;

import com.sonchae.cart.service.CartService;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import com.sonchae.payment.domain.OrderPayment;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.stock.service.StockService;
import com.sonchae.wallet.service.WalletService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 결제의 각 트랜잭션 경계. {@link PaymentService} 가 트랜잭션 밖에서 순서대로 호출한다.
 *
 * <p>클래스를 나눈 이유는 self-invocation 때문이다 — 같은 클래스 안에서 메서드를 호출하면
 * 프록시를 거치지 않아 {@code @Transactional} 이 걸리지 않는다.
 *
 * <pre>
 * TX1  recordAttempt   시도 기록                    커밋
 * TX2  execute         거래 (ACID 가 필요한 범위)      커밋 또는 롤백
 * TX3  markFailed      실패 기록                    커밋 (TX2 롤백 후)
 * TX4  clearCart       장바구니 정리                 커밋 (거래의 구성 요소가 아니다)
 * </pre>
 *
 * 순차적으로 호출되므로 커넥션 동시 점유는 항상 1개다.
 *
 * <p><b>모든 트랜잭션에 상한을 둔다.</b> 상한이 없으면 트랜잭션이 사는 동안 커넥션을 쥐고,
 * 문장마다 락을 기다리면(MyBatis {@code default-statement-timeout: 5}) 한 요청이 수십 초를 점유한다.
 * 풀이 10개라서 인기 상품 하나의 재고 경합이 상품 조회·로그인까지 전부 세운다.
 * {@code innodb_lock_wait_timeout} 기본값은 50초라 DB 쪽에서도 끊어주지 않는다.
 */
@Service
@RequiredArgsConstructor
public class PaymentProcessor {

    /**
     * 트랜잭션 상한(초). <b>초기값이고 측정 전 추정치다</b> — 정상 경로는 수십 ms 안에 끝난다.
     * HikariCP {@code connection-timeout} 과 같은 값으로 둬서 한 요청의 전체 예산이 두 배를 넘지 않게 했다.
     * k6 로 락 대기 분포를 보고 조정한다 (engineering/03 참고).
     */
    private static final int TX_TIMEOUT_SECONDS = 3;

    private final OrderPaymentMapper orderPaymentMapper;
    private final OrderService orderService;
    private final WalletService walletService;
    private final StockService stockService;
    private final CartService cartService;

    /** TX1 — 주문 조회·소유권 확인·결제 가능 검증 후 시도를 기록한다. */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public Long recordAttempt(Long userId, Long orderId, PaymentMethod method) {
        int amount = orderService.getPayableAmount(userId, orderId);
        OrderPayment payment = OrderPayment.start(orderId, method, amount);
        orderPaymentMapper.insert(payment);
        return payment.getId();
    }

    /**
     * TX2 — 거래. 잔액·재고·원장·주문 상태가 <b>같이 성립하거나 같이 롤백</b>된다.
     *
     * <p>TX1 과 TX2 사이에 틈이 있어 그 사이 다른 요청이 결제할 수 있다. 금액을 다시 읽어
     * 재검증하지만 그것도 보장이 아니다 — <b>최종 판정은 조건부 UPDATE 의 적용 행 수</b>다
     * (잔액·재고·주문 전이 세 곳 모두).
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public PaymentResponse execute(Long userId, Long orderId, Long paymentId, PaymentMethod method) {
        int amount = orderService.getPayableAmount(userId, orderId);

        // 락을 쥐기 전에 읽을 수 있는 것은 먼저 읽는다 — 아래 차감이 wallet 행을 잠근 뒤 이 SELECT 를
        // 하면 왕복 한 번만큼 락을 더 쥔다. 스냅샷은 위 getPayableAmount 에서 잡혀 보는 값은 같다.
        // product_id 순으로 정렬돼 돌아온다 — 락 획득 순서를 고정해 데드락을 막는다
        List<OrderItemRow> items = orderService.getItems(orderId);

        int balanceAfter = walletService.deductForOrder(userId, amount, orderId);

        for (OrderItemRow item : items) {
            stockService.deductForOrder(item.productId(), item.quantity(), orderId);
        }

        orderService.markPaid(orderId);
        orderPaymentMapper.updatePaid(paymentId);
        return PaymentResponse.paid(paymentId, orderId, method, amount, balanceAfter);
    }

    /** TX3 — TX2 가 롤백된 뒤 실패를 기록한다. 본 트랜잭션에 묶으면 롤백과 함께 사라진다. */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public void markFailed(Long paymentId, String failCode) {
        orderPaymentMapper.updateFailed(paymentId, failCode);
    }

    /** TX4 — 장바구니 정리. 거래의 구성 요소가 아니라 사용자 편의다. 실패해도 결제는 유효하다. */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public int clearCart(Long userId, List<Long> cartItemIds) {
        return cartService.removeOrdered(userId, cartItemIds);
    }
}
