package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.controller.dto.response.PaymentResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 결제 조율자. <b>트랜잭션을 걸지 않는다</b> — 트랜잭션 경계를 {@link PaymentProcessor} 의
 * 메서드로 나누고 순서대로 호출한다.
 *
 * <p>REQUIRES_NEW 중첩을 쓰지 않은 이유: 중첩하면 바깥 트랜잭션이 열려 있는 동안 안쪽이
 * 별도 커넥션을 써서 <b>동시에 2개를 점유</b>한다. 풀이 10개면 유효 동시 처리가 절반으로 줄어든다.
 * 조율을 트랜잭션 밖으로 빼면 순차적으로 얻고 반납해 동시 점유가 1개다.
 *
 * <p>잔액 결제는 외부 호출이 없어 로컬 ACID 로 완결된다. 토스 바로결제(2-c)는 외부 승인이 끼어
 * 대사·보상이 필요해지는데, 같은 자리에서 수단만 갈린다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentProcessor processor;

    public PaymentResponse pay(Long userId, Long orderId, PaymentRequest request) {
        if (request.method() != PaymentMethod.WALLET) {
            throw new GeneralException(PaymentErrorCode._UNSUPPORTED_METHOD);
        }

        Long paymentId = processor.recordAttempt(userId, orderId, request.method());   // TX1

        PaymentResponse response;
        try {
            response = processor.execute(userId, orderId, paymentId, request.method()); // TX2
        } catch (GeneralException e) {
            markFailedQuietly(paymentId, e.getCode().getCode());                        // TX3
            throw e;
        } catch (RuntimeException e) {
            // 타임아웃·DB 오류. GeneralException 만 잡으면 시도가 PENDING 으로 영구히 남는다.
            // TX2 는 통째로 롤백됐으므로 재시도가 안전하다 → 503
            log.error("결제 처리 실패 orderId={} paymentId={}", orderId, paymentId, e);
            markFailedQuietly(paymentId, PaymentErrorCode._PAYMENT_UNAVAILABLE.getCode());
            throw new GeneralException(PaymentErrorCode._PAYMENT_UNAVAILABLE);
        }

        // TX4 — 실패해도 결제는 유효하다. 에러를 올리면 사용자가 "결제 실패" 로 오해한다
        try {
            processor.clearCart(userId, request.clearCartItemIds());
        } catch (Exception e) {
            log.warn("결제 성공 후 장바구니 정리 실패 orderId={} paymentId={}", orderId, paymentId, e);
        }
        return response;
    }

    /**
     * 실패 기록이 실패해도 <b>원래 실패 사유를 덮지 않는다</b>.
     * 여기서 예외를 올리면 사용자가 "잔액 부족" 대신 DB 오류를 받는다.
     */
    private void markFailedQuietly(Long paymentId, String failCode) {
        try {
            processor.markFailed(paymentId, failCode);
        } catch (RuntimeException e) {
            log.error("결제 실패 기록 실패 paymentId={} failCode={}", paymentId, failCode, e);
        }
    }
}
