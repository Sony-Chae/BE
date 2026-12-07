package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.service.OrderService;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.response.RefundResponse;
import com.sonchae.payment.mapper.OrderPaymentMapper;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import com.sonchae.stock.service.StockService;
import com.sonchae.wallet.service.WalletService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 환불 조율자. <b>환불은 삭제가 아니라 반대 방향의 새 거래다</b> —
 * 결제 기록을 지우지 않고 원장에 REFUND 한 줄을 추가한다.
 *
 * <pre>
 * wallet_ledger
 *   PAYMENT  -14100  →  잔액 35900
 *   REFUND   +14100  →  잔액 50000      두 줄이 남는다. 상계가 아니다
 * </pre>
 *
 * <p><b>왜 제3의 클래스인가</b> — "주문 취소" 라서 OrderService 에 넣고 싶지만,
 * 그러면 {@code order → payment} 의존이 생겨 기존 {@code payment → order}(결제)와 순환이 된다.
 * Spring 은 생성자 주입 순환을 거부하므로 기동이 실패한다.
 * 조율자를 따로 두면 아무도 이 클래스를 의존하지 않아 순환이 생기지 않는다.
 *
 * <p><b>트랜잭션이 하나뿐인 이유</b> — 결제는 TX 를 4개로 나눴지만(시도 기록·거래·실패 기록·장바구니),
 * 환불은 외부 호출이 없고 시도 이력을 쌓을 대상도 아니다. 실패하면 아무것도 바뀌지 않고
 * 사용자가 다시 누르면 된다.
 *
 * <p><b>토스 환불은 경계가 달라진다</b> (미설계) — 외부 취소 호출을 트랜잭션 밖으로 빼야 하고
 * {@code pg_transaction.status} 에 "취소 요청 중" 상태가 필요해진다. 2-c 단계에서 정한다.
 */
@Service
@RequiredArgsConstructor
public class RefundService {

    private final OrderPaymentMapper orderPaymentMapper;
    private final OrderService orderService;
    private final WalletService walletService;
    private final StockService stockService;

    @Transactional
    public RefundResponse refund(Long userId, Long orderId) {
        // 404 — 없거나 남의 주문이면 여기서 끝난다 (존재 자체를 숨긴다)
        orderService.verifyOwner(userId, orderId);

        // 환불액은 orders.total_amount 가 아니라 실제로 받은 금액이다.
        // 둘은 같아야 하지만 다르면 받은 쪽이 진실이다
        OrderPaymentRow payment = orderPaymentMapper.findPaidByOrderId(orderId)
                .orElseThrow(() -> new GeneralException(PaymentErrorCode._ORDER_NOT_REFUNDABLE));

        if (payment.method() != PaymentMethod.WALLET) {
            throw new GeneralException(PaymentErrorCode._UNSUPPORTED_REFUND_METHOD);
        }

        // 이중 환불 1차 방어 — 조건부 UPDATE 의 적용 행 수. 0 이면 이미 환불됐다.
        // 2차 방어는 아래 원장 INSERT 의 uk_ledger_ref ('ORDER', orderId, 'REFUND')
        orderService.markCanceledFromPaid(userId, orderId);

        int balanceAfter = walletService.restoreForOrder(userId, payment.amount(), orderId);

        // getItems 가 product_id 순으로 정렬해 돌려준다 — 결제와 같은 순서로 잡아 데드락을 막는다
        for (OrderItemRow item : orderService.getItems(orderId)) {
            stockService.restoreForOrder(item.productId(), item.quantity(), orderId);
        }

        orderPaymentMapper.updateCanceled(payment.paymentId());
        return RefundResponse.of(payment.paymentId(), orderId, payment.amount(), balanceAfter);
    }
}
