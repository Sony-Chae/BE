package com.sonchae.payment.service;

import com.sonchae.cart.service.CartService;
import com.sonchae.coupon.service.CouponUsageService;
import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import com.sonchae.payment.domain.OrderPayment;
import com.sonchae.payment.domain.PgTransaction;
import com.sonchae.payment.mapper.PgTransactionMapper;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.payment.toss.TossError;
import com.sonchae.payment.toss.TossPaymentResponse;
import java.util.Optional;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.stock.service.StockService;
import com.sonchae.wallet.service.WalletService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
@Slf4j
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
    private final PgTransactionMapper pgTransactionMapper;
    private final OrderService orderService;
    private final WalletService walletService;
    private final StockService stockService;
    private final CartService cartService;
    private final CouponUsageService couponUsageService;

    /** TX1 — 주문 조회·소유권 확인·결제 가능 검증 후 시도를 기록한다. */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public Long recordAttempt(Long userId, Long orderId, PaymentMethod method) {
        orderService.lockOrder(orderId);   // 시도 금액을 기록하는 동안 쿠폰이 바뀌지 않게 한다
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
        orderService.lockOrder(orderId);
        int amount = orderService.getPayableAmount(userId, orderId);

        // 락을 쥐기 전에 읽을 수 있는 것은 먼저 읽는다 — 아래 차감이 wallet 행을 잠근 뒤 이 SELECT 를
        // 하면 왕복 한 번만큼 락을 더 쥔다. 스냅샷은 위 getPayableAmount 에서 잡혀 보는 값은 같다.
        // product_id 순으로 정렬돼 돌아온다 — 락 획득 순서를 고정해 데드락을 막는다
        List<OrderItemRow> items = orderService.getItems(orderId);

        List<Long> couponHistoryIds = orderService.getCouponHistoryIds(orderId);

        int balanceAfter = walletService.deductForOrder(userId, amount, orderId);
        couponUsageService.use(couponHistoryIds, orderId);   // 다른 주문이 먼저 썼으면 409, 전체 롤백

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

    // ---------- 토스 바로결제 ----------

    /**
     * TX — 결제 시도 생성 + <b>재고 점유</b>. 결제창을 띄우기 전에 한 트랜잭션으로 끝낸다.
     *
     * <p>재고를 승인 전에 확보하는 이유: 외부 승인과 재고 차감을 한 트랜잭션에 넣을 수 없어
     * 그 사이가 결제창만큼 벌어진다. 승인 후에 차감하면 품절이 드러났을 때
     * <b>돈을 받고 취소</b>해야 하는데, PG 취소까지 실패하면 복구가 불가능하다.
     * 묶인 재고는 시간이 지나면 풀리므로 복구 가능한 쪽으로 위험을 옮긴다.
     *
     * <p>재고가 부족하면 전체가 롤백된다 — 거래 기록도 점유도 남지 않고 돈도 움직이지 않았다.
     *
     * <p>{@code getPayableAmount} 가 소유권과 만료를 함께 검사한다.
     * 만료는 <b>여기서만</b> 본다 — 확정 단계에서 또 보면 이미 승인받은 건을 막게 된다.
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public PgTransaction startPgPayment(Long userId, Long orderId) {
        orderService.lockOrder(orderId);
        int amount = orderService.getPayableAmount(userId, orderId);

        PgTransaction transaction = PgTransaction.startOrderPayment(amount);
        pgTransactionMapper.insert(transaction);

        OrderPayment payment = OrderPayment.startWithPg(orderId, transaction.getId(), amount);
        orderPaymentMapper.insert(payment);

        // 쿠폰도 재고처럼 승인 전에 잡는다. 승인 뒤에 "이미 쓴 쿠폰" 이 드러나면 돈을 받고 취소해야 한다
        couponUsageService.use(orderService.getCouponHistoryIds(orderId), orderId);

        // product_id 순으로 정렬돼 돌아온다 — 락 획득 순서를 고정해 데드락을 막는다
        for (OrderItemRow item : orderService.getItems(orderId)) {
            stockService.reserveForOrder(item.productId(), item.quantity(), orderId);
        }
        return transaction;
    }

    /** 소유권을 쿼리 조건으로 확인한다. 남의 것이면 안 찾힌다. */
    @Transactional(readOnly = true)
    public Optional<PgPaymentRow> findPgPayment(Long userId, Long orderId) {
        return orderPaymentMapper.findPgPaymentByOrderId(orderId, userId);
    }

    /**
     * 승인을 맡는다. {@code REQUESTED → CONFIRMING} 전이 자체가 락이다 —
     * 상태를 안 바꾸면 동시 요청 두 건이 같은 조건을 통과해 둘 다 토스를 호출한다.
     * 결제키를 승인 전에 저장해야 응답이 유실됐을 때 조회할 수단이 생긴다.
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean claimPg(Long pgTransactionId, String paymentKey) {
        return pgTransactionMapper.claimConfirming(pgTransactionId, paymentKey) == 1;
    }

    /**
     * TX — 승인 반영. <b>재고는 이미 점유 단계에서 차감됐다</b>.
     * 그래서 여기서는 재고를 건드리지 않고, 점유 이력({@code ORDER_RESERVED})이 그대로 남는다.
     *
     * <p>잔액을 거치지 않으므로 {@code wallet_ledger} 에도 들어가지 않는다 —
     * 바로결제 후 {@code balance == Σ ledger} 가 <b>변하지 않아야</b> 한다.
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public void applyPgPayment(PgPaymentRow row, TossPaymentResponse payment) {
        if (pgTransactionMapper.markApproved(row.pgTransactionId(), payment.status(),
                payment.method(), payment.approvedAt(), payment.rawBody()) != 1) {
            // 읽고 나서 쓰기 사이에 다른 쪽이 상태를 확정했다. 뒤따르는 주문·결제 반영도 멈춘다 —
            // 거래는 FAILED 인데 주문은 PAID 인 상태를 만들지 않는다
            log.error("승인을 반영할 수 없다. 이미 확정된 거래다 orderId={} pgTransactionId={}",
                    row.orderId(), row.pgTransactionId());
            throw new GeneralException(ChargeErrorCode._NOT_CONFIRMABLE);
        }
        orderService.markPaidFromPg(row.orderId());
        orderPaymentMapper.updatePaid(row.paymentId());
    }


    /**
     * 진행 중인 외부 결제 전체. 승인 전 취소가 이것들을 모두 끝내야 한다.
     * 호출부가 주문 소유권을 이미 확인한 뒤에 쓴다.
     */
    @Transactional(readOnly = true)
    public List<PgPaymentRow> findInFlightPgPayments(Long orderId) {
        return orderPaymentMapper.findInFlightPgPaymentsByOrderId(orderId);
    }

    /** 소유권 검사가 없다. 웹훅·대사에서만 쓴다. */
    @Transactional(readOnly = true)
    public Optional<PgPaymentRow> findPgPaymentForSystem(Long pgTransactionId) {
        return orderPaymentMapper.findPgPaymentByPgTransactionId(pgTransactionId);
    }

    /**
     * TX — <b>terminate: 승인 전에 거래를 끝낸다</b> + 점유 해제.
     *
     * <p>돈이 움직이지 않았으므로 되돌릴 돈이 없다. 점유한 재고만 푼다.
     * 승인 후 취소는 {@code cancel} 쪽이고({@code OrderCancelService}) 그쪽은
     * 잔액을 복구하며 원장에 REFUND 를 남긴다.
     *
     * <pre>
     * terminate   승인 전 종료   자원만 푼다. 원장에 안 쓴다     FAILED · EXPIRED
     * cancel      승인 후 취소   환불 + 자원 복구               CANCELED
     * </pre>
     *
     * <p>이게 바로결제에만 있는 단계다. 충전은 되돌릴 자원이 없지만,
     * 바로결제는 재고를 묶어둔 상태라 풀어주지 않으면 <b>다른 사용자가 그 상품을 못 산다.</b>
     *
     * <p>호출 조건이 엄격하다 — <b>승인이 없었다는 것이 확정된 뒤에만</b> 부른다.
     * 결과를 모르는 상태에서 풀면 승인된 주문의 재고가 다른 사람에게 팔린다 (이중 판매).
     *
     * <p><b>결제 실패라는 사건의 유일한 처리 지점이다.</b> confirm 4xx 거절·대사 확정·
     * (앞으로) 바로결제 웹훅이 모두 여기로 온다. 트리거마다 따로 쓰면 가드가 빠진다 —
     * 실제로 전에는 confirm 경로가 적용 행 수를 보지 않아 재고를 무조건 풀었다.
     *
     * @param expired true 면 {@code EXPIRED}, false 면 {@code FAILED}
     * @return 이 호출이 전이를 맡았는가. false 면 이미 확정된 건이라 아무것도 하지 않았다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean terminatePgPayment(PgPaymentRow row, TossError error, boolean expired) {
        // 상태 전이를 먼저 잠근다. 0 행이면 이미 확정된 건이므로 재고를 풀지 않는다 —
        // 해제는 무조건 '+' 라서 가드가 없으면 부를 때마다 재고가 생긴다
        int applied = expired
                ? pgTransactionMapper.markExpired(row.pgTransactionId())
                : pgTransactionMapper.markFailed(row.pgTransactionId(),
                        error == null ? null : error.code(),
                        error == null ? null : error.message());
        if (applied == 0) {
            return false;
        }
        releaseAfterTermination(row, error);
        return true;
    }

    /**
     * TX — <b>사용자 취소로 끝낸다.</b> {@code REQUESTED} 인 거래만 대상이다.
     *
     * <p>{@code CONFIRMING} 을 건드리지 않는 이유: confirm 이 이미 토스에 보냈을 수 있고,
     * 그 승인 응답이 {@code markApproved} 로 상태를 덮어쓴다. 그러면 재고는 풀렸는데
     * 주문이 PAID 가 되어 <b>같은 재고가 두 번 팔린다.</b>
     * 돈이 움직였는지 아는 쪽(confirm·대사)이 끝내야 한다.
     *
     * @return 처리권을 잡았는가. false 면 confirm 이 먼저 잡았다 → 취소를 거절해야 한다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean terminateBeforeConfirm(PgPaymentRow row) {
        if (pgTransactionMapper.markExpiredBeforeConfirm(row.pgTransactionId()) == 0) {
            return false;
        }
        releaseAfterTermination(row, null);
        return true;
    }

    // ---------- 취소 (OrderCancelService 가 쓰는 트랜잭션 경계) ----------

    /**
     * TX — <b>결제 전 취소.</b> 진행 중인 외부 결제를 모두 끝내고 주문을 취소한다.
     *
     * <p><b>한 트랜잭션이어야 한다.</b> 거래가 여러 건일 수 있고(결제 버튼을 두 번 누르면
     * 점유도 두 번이다) 하나라도 처리권을 못 잡으면 예외로 앞서 푼 재고까지 되돌려야 한다 —
     * 재고가 절반만 풀린 채 주문이 안 취소된 상태를 만들지 않는다.
     *
     * <p>그래서 거절 판단이 이 트랜잭션 안에 있다. 롤백이 전이의 짝이다.
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public void cancelBeforePayment(Long userId, Long orderId) {
        for (PgPaymentRow payment : orderPaymentMapper.findInFlightPgPaymentsByOrderId(orderId)) {
            if (!terminateBeforeConfirm(payment)) {
                // confirm 이 먼저 처리권을 잡았다 — 토스에 이미 보냈을 수 있다.
                // 승인 결과를 기다려야 하고, PAID 가 되면 그때 환불로 취소한다
                log.info("결제 승인이 진행 중이라 취소를 거절한다 orderId={} paymentId={}",
                        orderId, payment.paymentId());
                throw new GeneralException(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS);
            }
        }
        orderService.markCanceledFromPending(userId, orderId);
        couponUsageService.release(orderId);
    }

    /**
     * TX — <b>잔액 결제의 환불.</b> 상태 전이를 가장 먼저 해서 이중 취소를 잠근 뒤 돈을 만진다.
     * 2차 방어는 원장의 {@code uk_ledger_ref ('ORDER', orderId, 'REFUND')} 다.
     *
     * <p>외부 호출이 없어 전이·환불·재고가 한 트랜잭션에 묶인다 — 토스 취소와 갈리는 지점이다.
     *
     * @return 환불 후 잔액
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public int refundToWallet(Long userId, Long orderId, OrderPaymentRow payment) {
        orderService.markCanceledFromPaid(userId, orderId);           // 먼저 잠근다

        int balanceAfter = walletService.restoreForOrder(userId, payment.amount(), orderId);
        couponUsageService.release(orderId);
        restoreStock(orderId);
        orderPaymentMapper.updateCanceled(payment.paymentId());
        return balanceAfter;
    }

    /**
     * TX1 — <b>취소 처리권을 잡는다</b> ({@code APPROVED → CANCELING}).
     * 외부 호출 전에 커밋해야 동시 취소 두 건 중 하나만 토스를 부른다.
     *
     * @return 맡았으면 true. false 면 다른 요청·대사가 이미 맡았다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean claimCanceling(PgPaymentRow row) {
        return pgTransactionMapper.claimCanceling(row.pgTransactionId()) == 1;
    }

    /**
     * TX2 — <b>토스 취소가 성공한 뒤의 반영.</b> 승인과 순서가 반대다 —
     * 외부에서 돈이 돌아온 것을 확인한 뒤에야 주문을 CANCELED 로 적는다.
     *
     * <p>원장에 아무것도 쓰지 않는다. 바로결제는 잔액을 거치지 않았으므로
     * {@code balance == Σ ledger} 가 <b>변하지 않아야</b> 한다.
     *
     * <p>소유권 조건 없이 주문을 취소한다. 사용자 요청은 {@code findPgPayment} 가 이미
     * {@code orders.user_id} 로 확인했고, 대사에는 사용자 컨텍스트가 없다 —
     * 여기서 다시 걸면 대사가 같은 코드를 쓸 수 없다 (사건 하나, 처리 한 곳).
     *
     * @return 이 호출이 확정을 맡았는가. false 면 대사가 먼저 확정해 재고를 건드리지 않았다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean applyPgCancel(PgPaymentRow row, String pgStatus) {
        if (pgTransactionMapper.markCanceled(row.pgTransactionId(), pgStatus) == 0) {
            return false;
        }
        orderService.markCanceledFromPaidBySystem(row.orderId());
        couponUsageService.release(row.orderId());
        restoreStock(row.orderId());
        orderPaymentMapper.updateCanceled(row.paymentId());
        return true;
    }

    /**
     * TX — <b>취소를 포기한다</b> ({@code CANCELING → APPROVED}).
     * 확정적으로 거절된 경우에만 부른다 — 결과를 모르는 실패는 {@code CANCELING} 으로 남겨 대사가 본다.
     *
     * <p>되돌릴 자원이 없다. 주문은 아직 {@code PAID} 고 재고도 그대로다.
     *
     * @return 되돌렸는가. false 면 그 사이 다른 쪽이 취소를 확정했다 —
     *         그걸 {@code APPROVED} 로 덮으면 토스는 취소했는데 우리는 결제 상태가 된다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean abandonCancel(PgPaymentRow row, TossError error) {
        return pgTransactionMapper.revertToApproved(row.pgTransactionId(),
                error == null ? null : error.code(),
                error == null ? null : error.message()) == 1;
    }

    /**
     * 취소된 주문의 재고를 되돌린다. {@code ORDER_CANCELED} 이력을 남긴다 —
     * 승인 전 종료({@code ORDER_RELEASED})와 구분해야 "팔린 것을 되돌린 것" 과
     * "묶어둔 것을 푼 것" 이 섞이지 않는다.
     *
     * <p>결제와 같은 {@code product_id} 순서로 잡는다 — 순서가 다르면 데드락이 난다.
     */
    private void restoreStock(Long orderId) {
        for (OrderItemRow item : orderService.getItems(orderId)) {
            stockService.restoreForOrder(item.productId(), item.quantity(), orderId);
        }
    }

    /** 종료 뒤처리 — 진입점이 둘이라도 자원을 되돌리는 코드는 한 곳이다. */
    private void releaseAfterTermination(PgPaymentRow row, TossError error) {
        orderPaymentMapper.updateFailed(row.paymentId(), error == null ? null : error.code());
        releaseCouponsIfUnpaid(row.orderId());

        for (OrderItemRow item : orderService.getItems(row.orderId())) {
            stockService.releaseForOrder(item.productId(), item.quantity(), row.orderId());
        }
    }

    /**
     * 끝난 결제 시도가 잡아 둔 쿠폰을 돌려준다. 재고는 시도마다 따로 잡지만 <b>쿠폰은 주문에 하나로 잡으므로</b>
     * 다른 시도가 쓰고 있으면 풀지 않는다 (결제 버튼을 두 번 눌러 하나만 만료된 경우, 다른 시도로 이미 결제된 경우).
     *
     * <p>주문 행을 먼저 잠가야 판정하는 사이에 새 결제가 시작되지 않는다.
     */
    private void releaseCouponsIfUnpaid(Long orderId) {
        if (orderService.lockOrder(orderId) == OrderStatus.PAID) {
            return;
        }
        if (orderPaymentMapper.findInFlightPgPaymentsByOrderId(orderId).isEmpty()) {
            couponUsageService.release(orderId);
        }
    }
}
