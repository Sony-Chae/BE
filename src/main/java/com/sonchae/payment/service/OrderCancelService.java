package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.response.OrderCancelResponse;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.stock.service.StockService;
import com.sonchae.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문 취소. <b>취소는 행위이고 환불은 그 수단이다.</b>
 *
 * <pre>
 * 주문 취소  →  환불을 필요로 할 수 있다 (PAID 일 때)
 * 충전 취소  →  환불을 필요로 할 수 있다 (PG 취소 + 잔액 차감)
 * 환불      →  취소를 의미하지 않는다        부분 환불·보상 환불은 주문을 유지한다
 * </pre>
 *
 * <p>그래서 환불을 엔드포인트로 노출하지 않고 수단으로만 쓴다
 * ({@code WalletService.restoreForOrder} · {@code StockService.restoreForOrder}).
 * 부분 환불·보상 환불이 생기면 같은 수단을 호출하는 행위를 추가하면 된다 — 기존 계약을 바꾸지 않는다.
 *
 * <p><b>왜 payment 패키지인가</b> — 취소는 결제 상태를 보고 분기하므로 결제를 아는 쪽이 처리해야 한다.
 * {@code order} 는 주문서를 만들고 보여주는 일만 하고 돈을 모른다.
 * 조율자를 {@code OrderService} 에 넣으면 {@code order → payment} 의존이 생겨
 * 기존 {@code payment → order} 와 순환이 되고 Spring 이 기동을 거부한다.
 *
 * <p><b>cancel 과 terminate 의 경계</b> — 갈리는 기준은 "돈이 움직였나" 이고,
 * 그게 되돌릴 대상을 정한다.
 *
 * <pre>
 * cancel      승인 후 취소   돈이 움직였다    →  환불 + 자원 복구   원장에 REFUND   CANCELED
 * terminate   승인 전 종료   돈이 안 움직였다  →  자원만 푼다       원장에 안 쓴다   FAILED · EXPIRED
 * </pre>
 *
 * terminate 는 {@code ChargeProcessor.terminateCharge} ·
 * {@code PaymentProcessor.terminatePgPayment} 가 담당한다.
 *
 * <p><b>취소와 승인은 동시에 성공할 수 없다</b> — 결제 전 취소가 진행 중인 PG 거래를
 * 조건부로 끝내고 적용 행 수로 판정한다. 막지 않으면 토스는 승인했는데 주문이 CANCELED 여서
 * 어느 상태로도 끝낼 수 없는 거래가 남는다 (돈을 받고 주문이 없다).
 *
 * <p><b>토스 환불은 경계가 달라진다</b> (미설계) — 외부 취소 호출을 트랜잭션 밖으로 빼야 하고
 * {@code pg_transaction.status} 에 "취소 요청 중" 상태가 필요해진다. 2-c 단계에서 정한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCancelService {

    private final OrderService orderService;
    private final PaymentProcessor paymentProcessor;
    private final OrderPaymentMapper orderPaymentMapper;
    private final WalletService walletService;
    private final StockService stockService;

    // 결제와 같은 wallet·stock 행을 잠근다 — 상한이 없으면 취소 쪽으로 풀이 고갈된다
    @Transactional(timeout = 3)
    public OrderCancelResponse cancel(Long userId, Long orderId) {
        OrderRow order = orderService.getOrderRow(userId, orderId);   // 없거나 남의 주문이면 404

        if (order.status() == OrderStatus.PENDING) {
            return cancelBeforePayment(userId, orderId);
        }
        if (order.status() == OrderStatus.PAID) {
            return cancelWithRefund(userId, orderId);
        }
        throw new GeneralException(OrderErrorCode._ORDER_NOT_CANCELABLE);
    }

    /**
     * 결제 전 취소. 되돌릴 자원이 없어 상태만 바꾼다.
     * 만료된 주문서(PENDING 이지만 expires_at 지남)도 허용한다 — 목록에서 치우는 행위다.
     */
    private OrderCancelResponse cancelBeforePayment(Long userId, Long orderId) {
        terminateInFlightPgPayments(orderId);
        orderService.markCanceledFromPending(userId, orderId);
        return OrderCancelResponse.withoutRefund(orderId);
    }

    /**
     * 진행 중인 외부 결제를 모두 끝내고 점유한 재고를 푼다.
     *
     * <p><b>목록인 이유</b>: 결제 시작은 주문이 PENDING 인 동안 여러 번 가능하다.
     * 사용자가 결제 버튼을 두 번 누르면 거래가 둘 생기고 재고도 두 번 점유된다.
     * 최근 한 건만 끝내면 나머지 점유가 남는다.
     *
     * <p><b>하나라도 처리권을 못 잡으면 전체를 되돌린다.</b> 취소는 한 트랜잭션이라
     * 예외 하나로 앞서 푼 재고까지 롤백된다 — 재고가 절반만 풀린 채 주문이 안 취소된
     * 상태를 만들지 않는다.
     *
     * <p>잔액 결제만 쓰는 주문은 목록이 비어 있어 아무 일도 하지 않는다.
     */
    private void terminateInFlightPgPayments(Long orderId) {
        for (PgPaymentRow payment : paymentProcessor.findInFlightPgPayments(orderId)) {
            if (!paymentProcessor.terminateBeforeConfirm(payment)) {
                // confirm 이 먼저 처리권을 잡았다 — 토스에 이미 보냈을 수 있다.
                // 승인 결과를 기다려야 하고, PAID 가 되면 그때 환불로 취소한다
                log.info("결제 승인이 진행 중이라 취소를 거절한다 orderId={} paymentId={}",
                        orderId, payment.paymentId());
                throw new GeneralException(OrderErrorCode._ORDER_PAYMENT_IN_PROGRESS);
            }
        }
    }

    /**
     * 결제 후 취소 = 환불. 환불은 삭제가 아니라 반대 방향의 새 거래다 —
     * 결제 기록을 지우지 않고 원장에 REFUND 를 추가해 PAYMENT·REFUND 두 줄이 남는다.
     *
     * <p>상태 전이를 가장 먼저 한다. 조건부 UPDATE 의 적용 행 수가 이중 취소의 1차 방어선이고,
     * 돈을 만지기 전에 "내가 이 취소를 맡았다" 를 잠가야 한다.
     * 2차 방어는 원장의 {@code uk_ledger_ref ('ORDER', orderId, 'REFUND')} 다.
     */
    private OrderCancelResponse cancelWithRefund(Long userId, Long orderId) {
        // 환불액은 orders.total_amount 가 아니라 실제로 받은 금액이다.
        // 둘은 같아야 하지만 다르면 받은 쪽이 진실이다
        OrderPaymentRow payment = orderPaymentMapper.findPaidByOrderId(orderId)
                .orElseThrow(() -> new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE));

        if (payment.method() != PaymentMethod.WALLET) {
            throw new GeneralException(PaymentErrorCode._UNSUPPORTED_REFUND_METHOD);
        }

        orderService.markCanceledFromPaid(userId, orderId);           // 먼저 잠근다

        int balanceAfter = walletService.restoreForOrder(userId, payment.amount(), orderId);

        // getItems 가 product_id 순으로 정렬해 돌려준다 — 결제와 같은 순서로 잡아 데드락을 막는다
        for (OrderItemRow item : orderService.getItems(orderId)) {
            stockService.restoreForOrder(item.productId(), item.quantity(), orderId);
        }

        orderPaymentMapper.updateCanceled(payment.paymentId());
        return OrderCancelResponse.withRefund(orderId, payment.paymentId(), payment.amount(), balanceAfter);
    }
}
