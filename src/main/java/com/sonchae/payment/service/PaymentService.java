package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.constants.PaymentMethod;
import com.sonchae.payment.constants.PaymentStatus;
import com.sonchae.payment.constants.PgStatus;
import com.sonchae.payment.constants.ReconcileOutcome;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.PaymentRequest;
import com.sonchae.payment.domain.PgTransaction;
import com.sonchae.payment.exception.ChargeDeclinedException;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import com.sonchae.payment.toss.TossApiException;
import com.sonchae.payment.toss.TossClient;
import com.sonchae.payment.toss.TossPaymentResponse;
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

    /** 토스가 "이미 처리된 결제" 라고 답하는 코드. <b>실패가 아니라 "이미 승인됐다" 는 뜻이다</b> */
    private static final String ALREADY_PROCESSED = "ALREADY_PROCESSED_PAYMENT";

    /** 토스가 말하는 "취소됨". 우리 {@code PgStatus.CANCELED} 와 값이 같지만 출처가 다르다 */
    private static final String CANCELED = "CANCELED";

    /** 시크릿 키가 틀렸다. 사용자 잘못이 아니라 우리 설정 오류다 */
    private static final int UNAUTHORIZED = 401;

    private final PaymentProcessor processor;
    private final TossClient tossClient;

    public PaymentResponse pay(Long userId, Long orderId, PaymentRequest request) {
        if (request.method() == PaymentMethod.TOSS) {
            return startPg(userId, orderId);
        }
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

    // ---------- 토스 바로결제 ----------

    /**
     * 토스 결제 시작. 결제창을 띄우기 전에 거래를 기록하고 <b>재고를 점유한다</b>.
     *
     * <p>잔액 결제와 달리 한 요청으로 끝나지 않는다 — 외부 승인이 끼기 때문이다.
     * 그래서 {@code POST /payments} 의 의미가 수단에 따라 갈린다.
     *
     * <pre>
     * WALLET   결제를 완료한다          한 요청
     * TOSS     결제 시도를 만든다        결제창 → confirm 이 뒤따른다
     * </pre>
     */
    private PaymentResponse startPg(Long userId, Long orderId) {
        PgTransaction transaction = processor.startPgPayment(userId, orderId);   // TX
        PgPaymentRow row = processor.findPgPayment(userId, orderId)
                .orElseThrow(() -> new GeneralException(PaymentErrorCode._ORDER_NOT_PAYABLE));
        return PaymentResponse.pgStarted(row.paymentId(), orderId,
                transaction.getAmount(), transaction.getPgOrderId());
    }

    /**
     * 토스 결제 확정. 외부 응답별 정책은 <b>충전과 동일하다</b> —
     * 같은 {@code TossClient} 와 같은 분기를 쓴다. 다른 것은 반영 대상뿐이다
     * (잔액·원장이 아니라 주문 상태와 결제 시도).
     *
     * <p>실패 시 <b>점유한 재고를 해제한다</b>. 이것이 충전에 없던 단계다.
     */
    public PaymentResponse confirmPg(Long userId, Long orderId, ChargeConfirmRequest request) {
        PgPaymentRow row = processor.findPgPayment(userId, orderId)
                .orElseThrow(() -> new GeneralException(ChargeErrorCode._NOT_FOUND));

        // 이미 결제됐다. 409 를 주면 성공한 결제가 사용자에게 "실패" 로 보인다
        if (row.paymentStatus() == PaymentStatus.PAID) {
            return PaymentResponse.pgPaid(row.paymentId(), orderId, row.amount());
        }
        if (!Integer.valueOf(row.amount()).equals(request.amount())) {
            log.error("결제 금액 불일치 orderId={} 저장={} 요청={}", orderId, row.amount(), request.amount());
            throw new GeneralException(ChargeErrorCode._AMOUNT_MISMATCH);
        }
        if (!processor.claimPg(row.pgTransactionId(), request.paymentKey())) {
            throw new GeneralException(ChargeErrorCode._NOT_CONFIRMABLE);
        }

        TossPaymentResponse payment;
        try {
            // 금액은 우리 DB 값을 보낸다. 멱등키는 pgOrderId 라 재시도해도 중복 승인되지 않는다
            payment = tossClient.confirm(request.paymentKey(), row.pgOrderId(), row.amount());
        } catch (TossApiException e) {
            payment = onPgConfirmFailed(row, request.paymentKey(), e);
        }

        if (!payment.isDone()) {
            // 200 인데 DONE 이 아니다 — 아직 승인 전이다. CONFIRMING 으로 남겨 대사가 확정한다.
            // 재고는 풀지 않는다 — 승인됐을 가능성이 있는데 풀면 이중 판매가 된다
            log.error("결제 승인이 완료되지 않았다 orderId={} status={}", orderId, payment.status());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }

        processor.applyPgPayment(row, payment);
        return PaymentResponse.pgPaid(row.paymentId(), orderId, row.amount());
    }

    /**
     * 승인 호출이 200 이 아니었다. <b>"확정 실패" 와 "결과를 모른다" 를 가르는 것이 핵심이다.</b>
     *
     * <p>재고 때문에 충전보다 더 중요하다 — 결과를 모르는데 재고를 풀면
     * 승인된 주문의 재고가 다른 사람에게 팔릴 수 있다 (이중 판매).
     */
    private TossPaymentResponse onPgConfirmFailed(PgPaymentRow row, String paymentKey,
                                                  TossApiException e) {
        if (ALREADY_PROCESSED.equals(e.code())) {
            log.warn("이미 승인된 결제다. 조회해서 반영한다 orderId={}", row.orderId());
            return tossClient.findByPaymentKey(paymentKey)
                    .orElseThrow(() -> new GeneralException(PaymentErrorCode._PG_UNAVAILABLE));
        }

        if (e.resultUnknown() || UNAUTHORIZED == (e.httpStatus() == null ? -1 : e.httpStatus())) {
            // CONFIRMING 으로 남는다. 재고도 풀지 않는다 — 승인됐을 수 있다
            log.error("결제 승인 결과를 알 수 없다 orderId={} status={} code={}",
                    row.orderId(), e.httpStatus(), e.code());
            throw new GeneralException(PaymentErrorCode._PG_UNAVAILABLE);
        }

        // 확정 실패다. 돈이 안 움직였으니 점유를 풀어준다 —
        // 대사와 같은 문을 지난다 (사건 하나, 처리 한 곳)
        processor.terminatePgPayment(row, e.error(), false);
        throw new ChargeDeclinedException(e.error());
    }

    /** 대사가 쓰는 조회. 소유권 검사가 없다 — 배치에는 사용자 컨텍스트가 없다. */
    public java.util.Optional<PgPaymentRow> findPgPaymentForReconcile(Long pgTransactionId) {
        return processor.findPgPaymentForSystem(pgTransactionId);
    }

    /**
     * 바로결제 한 건을 토스 기준으로 맞춘다. 충전의 {@code reconcile} 과 흐름이 같고
     * <b>실패·만료에서 점유한 재고를 해제하는 것</b>만 다르다.
     *
     * <p>해제 조건이 엄격하다 — <b>승인이 없었다는 것이 확정된 뒤에만</b> 푼다.
     * {@code IN_PROGRESS} 처럼 아직 모르는 상태에서는 점유를 유지한다.
     */
    public ReconcileOutcome reconcilePg(PgPaymentRow row) {
        if (row.pgStatus() == PgStatus.CANCELING) {
            // 취소를 보냈고 결과를 못 들었다. paymentStatus 는 아직 PAID 라서
            // 아래 조기 반환에 걸린다 — 반드시 먼저 갈라야 한다
            return reconcileCancel(row);
        }
        if (row.paymentStatus() == PaymentStatus.PAID || isClosed(row.pgStatus())) {
            // 종료된 건은 건드리지 않는다 — 재고 해제가 무조건 '+' 라서 두 번 풀면 재고가 생긴다
            return ReconcileOutcome.ALREADY;
        }
        if (row.pgPaymentKey() == null) {
            // confirm 을 보내지 않았다 → 승인이 없다 → 점유를 풀어도 안전하다
            processor.terminatePgPayment(row, null, true);
            log.info("승인 요청 전 결제를 만료하고 점유를 풀었다 orderId={}", row.orderId());
            return ReconcileOutcome.EXPIRED;
        }

        TossPaymentResponse verified = tossClient.findByPaymentKey(row.pgPaymentKey()).orElse(null);
        if (verified == null) {
            processor.terminatePgPayment(row, null, true);
            log.warn("토스가 모르는 결제를 만료하고 점유를 풀었다 orderId={}", row.orderId());
            return ReconcileOutcome.EXPIRED;
        }
        if (!row.pgOrderId().equals(verified.orderId())
                || !Integer.valueOf(row.amount()).equals(verified.totalAmount())) {
            // 점유를 풀지 않는다 — 데이터가 깨졌거나 위조다. 사람이 봐야 한다
            log.error("결제 대사 불일치 orderId={} 조회orderId={} 저장금액={} 조회금액={}",
                    row.orderId(), verified.orderId(), row.amount(), verified.totalAmount());
            return ReconcileOutcome.MISMATCH;
        }

        if (verified.isDone()) {
            // 점유한 재고가 그대로 판매로 확정된다
            processor.applyPgPayment(row, verified);
            log.info("결제를 복구했다 orderId={} amount={}", row.orderId(), row.amount());
            return ReconcileOutcome.APPLIED;
        }
        if (verified.isInProgress()) {
            // 승인될 수 있다. 점유를 유지한다
            return ReconcileOutcome.PENDING;
        }

        processor.terminatePgPayment(row, verified.failure(), "EXPIRED".equals(verified.status()));
        log.info("결제를 실패로 확정하고 점유를 풀었다 orderId={} status={}",
                row.orderId(), verified.status());
        return "EXPIRED".equals(verified.status()) ? ReconcileOutcome.EXPIRED : ReconcileOutcome.FAILED;
    }

    /**
     * 취소 결과를 토스에 물어 확정한다. <b>승인 대사와 방향이 반대다</b> —
     * 승인 대사는 "돈이 들어왔나" 를 보고, 이쪽은 "돈이 나갔나" 를 본다.
     *
     * <pre>
     * CANCELED     취소됐다       → 주문 취소 + 재고 복구를 마무리한다
     * DONE         안 됐다        → 승인 상태로 되돌린다. 사용자가 다시 시도할 수 있다
     * 조회 불가     판단 못 한다   → 손대지 않는다. 사람이 봐야 한다
     * </pre>
     *
     * <p>{@code DONE} 을 보고 되돌리는 것이 안전한 이유: 조회는 토스의 현재 상태이고,
     * 그게 {@code DONE} 이면 취소가 반영되지 않은 것이 확정이다.
     */
    private ReconcileOutcome reconcileCancel(PgPaymentRow row) {
        TossPaymentResponse verified = tossClient.findByPaymentKey(row.pgPaymentKey()).orElse(null);
        if (verified == null) {
            // 승인됐던 결제를 토스가 모른다 — 데이터가 깨졌다. 되돌리지도 확정하지도 않는다
            log.error("취소 대사: 토스가 모르는 결제다 orderId={}", row.orderId());
            return ReconcileOutcome.MISMATCH;
        }
        if (CANCELED.equals(verified.status())) {
            if (!processor.applyPgCancel(row, verified.status())) {
                return ReconcileOutcome.ALREADY;
            }
            log.info("취소를 복구했다 orderId={} amount={}", row.orderId(), row.amount());
            return ReconcileOutcome.APPLIED;
        }
        if (verified.isDone()) {
            processor.abandonCancel(row, verified.failure());
            log.info("취소가 반영되지 않아 승인으로 되돌렸다 orderId={}", row.orderId());
            return ReconcileOutcome.FAILED;
        }
        // 승인도 취소도 아닌 상태 (IN_PROGRESS 등). 다음 주기에 다시 본다
        return ReconcileOutcome.PENDING;
    }

    /** 더 진행할 수 없는 상태. 대사가 손대면 안 된다. {@code CANCELING} 은 진행 중이다. */
    private static boolean isClosed(PgStatus status) {
        return status != PgStatus.REQUESTED && status != PgStatus.CONFIRMING
                && status != PgStatus.CANCELING;
    }
}
