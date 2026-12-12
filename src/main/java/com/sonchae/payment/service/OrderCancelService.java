package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.constants.OrderStatus;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.response.OrderCancelResponse;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 주문 취소. <b>취소는 행위이고 환불은 그 수단이다.</b>
 *
 * <pre>
 * 주문 취소  →  환불을 필요로 할 수 있다 (PAID 일 때)
 * 환불      →  취소를 의미하지 않는다        부분 환불·보상 환불은 주문을 유지한다
 * </pre>
 *
 * <p>그래서 환불을 엔드포인트로 노출하지 않고 수단으로만 쓴다. 부분 환불·보상 환불이 생기면
 * 같은 수단을 호출하는 행위를 추가하면 된다 — 기존 계약을 바꾸지 않는다.
 *
 * <p><b>왜 payment 패키지인가</b> — 취소는 결제 상태를 보고 분기하므로 결제를 아는 쪽이 처리해야 한다.
 * {@code order} 는 주문서를 만들고 보여주는 일만 하고 돈을 모른다.
 * 조율자를 {@code OrderService} 에 넣으면 {@code order → payment} 의존이 생겨
 * 기존 {@code payment → order} 와 순환이 되고 Spring 이 기동을 거부한다.
 *
 * <p><b>이 클래스에 트랜잭션이 없다.</b> 토스 취소는 외부 호출이라 트랜잭션 안에서 부르면
 * 외부 지연만큼 DB 커넥션을 쥔다 (풀이 10개다). 그래서 조율만 하고 트랜잭션 경계는
 * {@code PaymentProcessor} 가 갖는다 — {@code PaymentService} 와 같은 구조다.
 *
 * <p><b>cancel 과 terminate 의 경계</b> — 갈리는 기준은 "돈이 움직였나" 이고,
 * 그게 되돌릴 대상을 정한다.
 *
 * <pre>
 * cancel      승인 후 취소   돈이 움직였다    →  환불 + 자원 복구   CANCELED
 * terminate   승인 전 종료   돈이 안 움직였다  →  자원만 푼다       FAILED · EXPIRED
 * </pre>
 *
 * <p><b>수단별로 순서가 반대다.</b> 이게 이 클래스의 핵심이다.
 *
 * <pre>
 * 잔액 결제   상태 전이 먼저 → 돈 복구     한 트랜잭션이라 실패하면 둘 다 롤백된다
 * 토스 결제   처리권만 먼저 → 외부 호출 → 확정
 *            외부 호출은 롤백되지 않는다. CANCELED 를 먼저 적으면
 *            "취소됐다고 적혔는데 돈은 안 돌려준" 상태가 되고 그건 되돌릴 수 없다
 * </pre>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderCancelService {

    /**
     * 토스가 "이미 취소된 결제" 를 알리는 코드(400). <b>실패가 아니라 성공이다</b> —
     * 우리 취소가 반영됐는데 응답만 유실됐을 때 재시도하면 이 코드가 온다.
     * 실패로 처리하면 돈은 돌려줬는데 주문이 PAID 로 남는다.
     */
    private static final String ALREADY_CANCELED = "ALREADY_CANCELED_PAYMENT";

    /** 토스에 넘기는 취소 사유. 최대 200자이고 토스 거래 내역에 그대로 보인다 */
    private static final String CANCEL_REASON = "고객 주문 취소";

    private final OrderService orderService;
    private final PaymentProcessor paymentProcessor;
    private final OrderPaymentMapper orderPaymentMapper;
    private final TossClient tossClient;

    public OrderCancelResponse cancel(Long userId, Long orderId) {
        OrderRow order = orderService.getOrderRow(userId, orderId);   // 없거나 남의 주문이면 404

        if (order.status() == OrderStatus.PENDING) {
            // 되돌릴 돈이 없다. 만료된 주문서도 허용한다 — 목록에서 치우는 행위다
            paymentProcessor.cancelBeforePayment(userId, orderId);
            return OrderCancelResponse.withoutRefund(orderId);
        }
        if (order.status() == OrderStatus.PAID) {
            return cancelWithRefund(userId, orderId);
        }
        throw new GeneralException(OrderErrorCode._ORDER_NOT_CANCELABLE);
    }

    /**
     * 결제 후 취소 = 환불. 환불은 삭제가 아니라 반대 방향의 거래다 —
     * 결제 기록을 지우지 않고 {@code order_payment} 를 CANCELED 로 남긴다.
     */
    private OrderCancelResponse cancelWithRefund(Long userId, Long orderId) {
        // 환불액은 orders.total_amount 가 아니라 실제로 받은 금액이다.
        // 둘은 같아야 하지만 다르면 받은 쪽이 진실이다
        OrderPaymentRow payment = orderPaymentMapper.findPaidByOrderId(orderId)
                .orElseThrow(() -> new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE));

        if (payment.method() == PaymentMethod.TOSS) {
            return cancelPgPayment(userId, orderId, payment);
        }
        int balanceAfter = paymentProcessor.refundToWallet(userId, orderId, payment);
        return OrderCancelResponse.withRefund(orderId, payment.paymentId(), payment.amount(), balanceAfter);
    }

    /**
     * 토스 결제 취소. <b>처리권 획득과 확정을 분리한다.</b>
     *
     * <pre>
     * TX1   APPROVED → CANCELING      적용 행 수가 처리권이다 (재고 복구에 DB 멱등 장치가 없다)
     * ──    POST /v1/payments/{paymentKey}/cancel
     * TX2   CANCELING → CANCELED      주문 취소 + 재고 복구
     * </pre>
     *
     * <p>원장에 쓰지 않는다 — 잔액을 거치지 않았으므로 {@code balance == Σ ledger} 가 변하면 안 된다.
     */
    private OrderCancelResponse cancelPgPayment(Long userId, Long orderId, OrderPaymentRow payment) {
        PgPaymentRow pgPayment = paymentProcessor.findPgPayment(userId, orderId)
                .orElseThrow(() -> new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE));

        if (!paymentProcessor.claimCanceling(pgPayment)) {
            // 다른 요청이나 대사가 이미 맡았다. 둘 다 통과하면 재고가 두 번 복구된다
            throw new GeneralException(PaymentErrorCode._CANCEL_IN_PROGRESS);
        }

        TossPaymentResponse canceled;
        try {
            canceled = tossClient.cancel(pgPayment.pgPaymentKey(), pgPayment.pgOrderId(), CANCEL_REASON);
        } catch (TossApiException e) {
            canceled = onCancelFailed(pgPayment, e);
        }

        if (!paymentProcessor.applyPgCancel(pgPayment, canceled.status())) {
            // 대사가 먼저 확정했다. 돈은 돌아갔고 주문도 취소됐으니 실패가 아니다
            log.info("취소가 이미 반영돼 있다 orderId={}", orderId);
        }
        return OrderCancelResponse.withPgRefund(orderId, payment.paymentId(), payment.amount());
    }

    /**
     * 취소 호출이 200 이 아니었다. <b>"취소 실패" 와 "결과를 모른다" 를 가른다.</b>
     *
     * <p>승인과 오분류 비용이 다르다. 승인에서 미확정을 실패로 적으면 받은 돈을 영구히 잃지만,
     * 취소에서 일시적 실패를 영구 실패로 적어도 <b>돈은 토스에 그대로 있고 주문은 PAID 로 남는다</b> —
     * 사용자가 다시 누르면 된다. 그래서 4xx 를 세분화하지 않는다
     * (은행 영업시간 {@code NOT_AVAILABLE_BANK} 처럼 일시적인 403 도 영구 실패로 처리한다).
     *
     * @return 이미 취소된 건이면 조회 결과. 그 외에는 예외로 끝난다
     */
    private TossPaymentResponse onCancelFailed(PgPaymentRow row, TossApiException e) {
        if (ALREADY_CANCELED.equals(e.code())) {
            // 성공이다. 우리가 보낸 취소가 반영됐는데 응답만 유실됐을 때 재시도하면 이 코드가 온다
            log.warn("이미 취소된 결제다. 조회해서 반영한다 orderId={}", row.orderId());
            return tossClient.findByPaymentKey(row.pgPaymentKey())
                    .orElseThrow(() -> new GeneralException(PaymentErrorCode._PG_UNAVAILABLE));
        }

        if (e.resultUnknown()) {
            // CANCELING 으로 남긴다. 취소됐는지 모르는데 APPROVED 로 되돌리면
            // 토스는 취소했고 우리는 결제 상태인 미정합이 된다 — 대사가 조회해서 확정한다
            log.error("취소 결과를 알 수 없다 orderId={} status={} code={}",
                    row.orderId(), e.httpStatus(), e.code());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }

        // 확정 거절이다. 처리권을 놓고 승인 상태로 돌아간다 — 주문은 PAID 로 유지된다
        log.warn("토스가 취소를 거절했다 orderId={} code={}", row.orderId(), e.code());
        if (!paymentProcessor.abandonCancel(row, e.error())) {
            // 그 사이 대사가 취소를 확정했다. 되돌리지 않은 것이 맞다 — 손으로 확인할 신호다
            log.error("취소 거절을 받았는데 이미 취소가 확정돼 있다 orderId={}", row.orderId());
        }
        throw new GeneralException(PaymentErrorCode._PG_NOT_CANCELABLE);
    }
}
