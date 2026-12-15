package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.constants.ChargeStatus;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeConfirmResponse;
import com.sonchae.payment.exception.ChargeDeclinedException;
import com.sonchae.payment.mapper.dto.ChargeRow;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
import com.sonchae.payment.controller.dto.response.ChargeStartResponse;
import com.sonchae.payment.domain.PgTransaction;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 잔액 충전 조율자. <b>트랜잭션을 걸지 않는다</b> — 경계를 {@link ChargeProcessor} 의
 * 메서드로 나누고 순서대로 호출하며, 외부 호출은 그 사이에서 한다.
 *
 * <p>토스 입장에서 충전과 주문 결제는 완전히 같은 결제다. 그래서 {@code payment/toss} 의
 * 클라이언트를 공유하고, 우리가 결과를 어디에 적는지만 다르다
 * ({@code pg_transaction.purpose} 가 그 구분을 들고 있다).
 *
 * <p><b>여기서 다루는 문제는 경합이 아니라 두 시스템 사이의 간격이다.</b>
 * 토스에 쓰기와 우리 DB 에 쓰기를 한 트랜잭션으로 묶을 수 없으므로 (dual write),
 * "항상 일치" 를 포기하고 "결국 일치" 를 만든다 — 어긋남을 발견하고, 멱등하게 복구하고,
 * 복구를 반드시 돌린다.
 *
 * <p>충전 조율이 {@code payment} 패키지에 있는 이유: 토스 클라이언트를 {@code wallet} 이
 * 의존하면 {@code wallet → payment} 가 생기고, {@code payment → wallet} 이 이미 있어
 * 순환이 된다 (Spring 이 기동을 거부한다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChargeService {

    /** 토스가 "이미 처리된 결제" 라고 답하는 코드. <b>실패가 아니라 "이미 승인됐다" 는 뜻이다</b> */
    private static final String ALREADY_PROCESSED = "ALREADY_PROCESSED_PAYMENT";

    /** 시크릿 키가 틀렸다. 사용자 잘못이 아니라 우리 설정 오류다 */
    private static final int UNAUTHORIZED = 401;

    private final ChargeProcessor processor;
    private final TossClient tossClient;

    /**
     * 충전 시작. 결제창을 띄우기 전에 거래를 DB 에 남긴다.
     *
     * <p>이 단계가 있어야 <b>"토스는 승인했는데 우리는 그 거래를 아예 모른다" 가 불가능</b>해진다.
     * 우리가 {@code orderId} 를 만들어 저장했으므로, 나중에 그 거래를 추적할 근거가 생긴다.
     */
    public ChargeStartResponse start(Long userId, ChargeStartRequest request) {
        PgTransaction transaction = processor.start(userId, request.amount());   // TX1
        return ChargeStartResponse.from(transaction);
    }

    /**
     * 충전 확정. 결제창 인증 후 프론트가 받은 {@code paymentKey} 로 승인을 요청한다.
     *
     * <p><b>외부 호출이 끼므로 한 트랜잭션으로 묶을 수 없다</b>(dual write).
     * "항상 일치" 를 포기하고 "결국 일치" 를 만든다 — 어긋남을 발견할 수 있게 상태를 남기고,
     * 복구가 멱등하게 되도록 DB 제약을 둔다.
     *
     * <pre>
     * 이미 반영됨        200 + 현재 잔액        멱등. 새로고침으로 또 와도 성공이다
     * 금액 불일치        409                   위조다. 토스를 부르지 않는다
     * 맡기 실패          409                   다른 요청이 진행 중이거나 이미 끝났다
     * 승인 성공          200 + 충전 후 잔액
     * </pre>
     */
    public ChargeConfirmResponse confirm(Long userId, String orderId, ChargeConfirmRequest request) {
        ChargeRow row = processor.findCharge(userId, orderId)
                .orElseThrow(() -> new GeneralException(ChargeErrorCode._NOT_FOUND));

        // 이미 잔액에 반영됐다. 409 를 주면 성공한 충전이 사용자에게 "실패" 로 보인다
        if (row.chargeStatus() == ChargeStatus.DONE) {
            return ChargeConfirmResponse.of(orderId, row.amount(), processor.currentBalance(userId));
        }

        // 클라이언트가 보낸 금액은 검증용이다. 다르면 외부 호출 자체를 하지 않는다
        if (!Integer.valueOf(row.amount()).equals(request.amount())) {
            log.error("충전 금액 불일치 orderId={} 저장={} 요청={}", orderId, row.amount(), request.amount());
            throw new GeneralException(ChargeErrorCode._AMOUNT_MISMATCH);
        }

        // 조건부 UPDATE 로 하나만 맡는다. 결제키도 여기서 저장돼 복구 수단이 확보된다
        if (!processor.claim(row.pgTransactionId(), request.paymentKey())) {
            throw new GeneralException(ChargeErrorCode._NOT_CONFIRMABLE);
        }

        TossPaymentResponse payment;
        try {
            // 금액은 우리 DB 값을 보낸다. 멱등키는 orderId 라 재시도해도 중복 승인되지 않는다
            payment = tossClient.confirm(request.paymentKey(), orderId, row.amount());
        } catch (TossApiException e) {
            payment = onConfirmFailed(row, request.paymentKey(), e);
        }

        if (!payment.isDone()) {
            // 200 인데 DONE 이 아니다 (IN_PROGRESS 등) — 아직 승인 전이다.
            // CONFIRMING 으로 남겨 대사가 확정하게 한다
            log.error("충전 승인이 완료되지 않았다 orderId={} status={}", orderId, payment.status());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }

        return ChargeConfirmResponse.of(orderId, row.amount(), processor.apply(row, payment));
    }

    /**
     * 승인 호출이 200 이 아니었다. <b>"확정 실패" 와 "결과를 모른다" 를 가르는 게 핵심이다.</b>
     *
     * <pre>
     * ALREADY_PROCESSED_PAYMENT  400 이지만 토스는 승인했다 → 조회해서 반영한다
     *                            실패로 묶으면 돈만 받고 잔액을 안 넣는다
     * 5xx · 타임아웃              결과를 모른다 → FAILED 로 적지 않는다
     * 401 UNAUTHORIZED_KEY       우리 설정 오류다 → 거래를 실패로 확정하지 않는다
     * 그 외 4xx                   카드사 거절 등 확정 실패 → FAILED 로 적고 사유를 details 에
     * </pre>
     */
    private TossPaymentResponse onConfirmFailed(ChargeRow row, String paymentKey, TossApiException e) {
        if (ALREADY_PROCESSED.equals(e.code())) {
            log.warn("이미 승인된 충전이다. 조회해서 반영한다 orderId={}", row.pgOrderId());
            return tossClient.findByPaymentKey(paymentKey)
                    .orElseThrow(() -> new GeneralException(PaymentErrorCode._PG_UNAVAILABLE));
        }

        if (e.resultUnknown() || UNAUTHORIZED == (e.httpStatus() == null ? -1 : e.httpStatus())) {
            // CONFIRMING 으로 남는다. 대사가 조회해서 확정한다 —
            // 여기서 FAILED 로 적으면 토스가 승인한 돈이 영구히 사라진다
            log.error("충전 승인 결과를 알 수 없다 orderId={} status={} code={}",
                    row.pgOrderId(), e.httpStatus(), e.code());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }

        processor.markFailed(row, e.error());
        throw new ChargeDeclinedException(e.error());
    }
}
