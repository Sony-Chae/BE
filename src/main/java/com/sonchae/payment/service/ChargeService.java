package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.code.error.PaymentErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.constants.ChargeStatus;
import com.sonchae.payment.constants.PgStatus;
import com.sonchae.payment.constants.ReconcileOutcome;
import com.sonchae.payment.constants.WebhookResult;
import com.sonchae.payment.controller.dto.request.ChargeConfirmRequest;
import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.request.TossWebhookRequest;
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

        // 대사와 같은 문을 지난다 (사건 하나, 처리 한 곳)
        processor.terminateCharge(row, e.error(), false);
        throw new ChargeDeclinedException(e.error());
    }

    /**
     * 웹훅으로 놓친 승인을 반영한다. <b>웹훅 본문의 값을 믿지 않는다.</b>
     *
     * <p>인증 없는 공개 엔드포인트라 누구나 보낼 수 있다. 본문의 {@code status: "DONE"} 을
     * 그대로 믿으면 <b>위조 웹훅 한 번에 무료 충전</b>이 된다. 그래서 본문은
     * "어느 거래에 관한 알림인가" 를 찾는 데만 쓰고, 승인 여부는 토스에 직접 조회해 확인한다.
     *
     * <p>조회 결과도 그대로 쓰지 않는다 — 공격자가 <b>남의 DONE 결제키</b>와 자기 주문번호를
     * 섞어 보낼 수 있으므로, 조회된 {@code orderId} 와 금액이 우리 거래와 같은지 대조한다.
     *
     * <p>이 경로가 노리는 것은 하나다 — {@code CONFIRMING} 으로 남은 거래,
     * 즉 "우리가 승인 요청을 보냈지만 결과를 못 들은" 건을 확정하는 것.
     */
    public WebhookResult applyFromWebhook(TossWebhookRequest request) {
        String orderId = request.orderId();
        if (orderId == null) {
            return WebhookResult.UNMATCHED;
        }

        ChargeRow row = processor.findChargeForSystem(orderId).orElse(null);
        if (row == null) {
            // 우리 거래가 아니다. 다른 상점의 웹훅이거나 위조다
            log.warn("모르는 거래의 웹훅 orderId={}", orderId);
            return WebhookResult.UNMATCHED;
        }
        if (row.pgPaymentKey() == null && row.chargeStatus() != ChargeStatus.DONE) {
            // 우리가 승인 요청을 보내지 않은 건이다. 웹훅만 보고 반영하지 않는다 —
            // 조회 수단(결제키)이 우리 것이 아니라 본문에서 온 값이 되기 때문이다.
            // 이 상태는 대사 배치가 전체 맥락을 보고 처리한다
            log.warn("승인 요청 전인 거래의 웹훅 orderId={} status={}", orderId, row.status());
            return WebhookResult.SKIPPED;
        }
        return toWebhookResult(reconcile(row));
    }

    /** 웹훅 로그에는 웹훅 관점의 결과를 적는다. 복구 자체는 대사와 같은 로직이다. */
    private WebhookResult toWebhookResult(ReconcileOutcome outcome) {
        return switch (outcome) {
            case APPLIED -> WebhookResult.APPLIED;
            case ALREADY -> WebhookResult.DUPLICATE;
            case MISMATCH -> WebhookResult.UNMATCHED;
            case ERROR -> WebhookResult.ERROR;
            // 상태를 확정했지만 잔액에 반영한 것은 없다
            case FAILED, EXPIRED, PENDING -> WebhookResult.SKIPPED;
        };
    }

    /** 대사가 쓰는 조회. 소유권 검사가 없다 — 배치에는 사용자 컨텍스트가 없다. */
    public java.util.Optional<ChargeRow> findChargeForReconcile(String pgOrderId) {
        return processor.findChargeForSystem(pgOrderId);
    }

    /**
     * 충전 한 건을 토스 기준으로 맞춘다. <b>웹훅과 대사 배치가 이것을 공유한다</b> —
     * 조회로 토스 쪽 상태를 확인하고 우리를 그쪽에 맞추는 일이 양쪽 다 같고,
     * 다른 것은 "누가 트리거하는가" 뿐이다 (push / pull).
     *
     * <p><b>우리가 저장한 결제키로만 조회한다.</b> 웹훅 본문의 값을 쓰면
     * 남의 DONE 결제키와 자기 주문번호를 섞어 보내는 공격이 통한다.
     * 조회 결과의 {@code orderId}·금액도 우리 거래와 대조한다.
     */
    public ReconcileOutcome reconcile(ChargeRow row) {
        if (row.chargeStatus() == ChargeStatus.DONE || isClosed(row.status())) {
            // findStale 은 REQUESTED·CONFIRMING 만 고르지만, 같은 건이 두 번 들어오거나
            // 웹훅과 배치가 겹칠 수 있다. 종료된 건은 건드리지 않는다
            return ReconcileOutcome.ALREADY;
        }
        if (row.pgPaymentKey() == null) {
            // 물어볼 수단이 없다 (orderId 조회는 우리 키로 막혀 있다).
            // confirm 을 보내지 않았다는 뜻이므로 승인도 없다 → 만료가 안전하다
            processor.terminateCharge(row, null, true);
            log.info("승인 요청 전 충전을 만료 처리했다 orderId={}", row.pgOrderId());
            return ReconcileOutcome.EXPIRED;
        }

        TossPaymentResponse verified = tossClient.findByPaymentKey(row.pgPaymentKey()).orElse(null);
        if (verified == null) {
            // 토스가 그 결제를 모른다 → 우리만 들고 있는 거래다
            processor.terminateCharge(row, null, true);
            log.warn("토스가 모르는 충전을 만료 처리했다 orderId={}", row.pgOrderId());
            return ReconcileOutcome.EXPIRED;
        }
        if (!row.pgOrderId().equals(verified.orderId())
                || !Integer.valueOf(row.amount()).equals(verified.totalAmount())) {
            // 상태를 바꾸지 않는다 — 데이터가 깨졌거나 위조다. 사람이 봐야 한다
            log.error("충전 대사 불일치 orderId={} 조회orderId={} 저장금액={} 조회금액={}",
                    row.pgOrderId(), verified.orderId(), row.amount(), verified.totalAmount());
            return ReconcileOutcome.MISMATCH;
        }

        if (verified.isDone()) {
            processor.apply(row, verified);
            log.info("충전을 복구했다 orderId={} amount={}", row.pgOrderId(), row.amount());
            return ReconcileOutcome.APPLIED;
        }
        if (verified.isInProgress()) {
            // 사용자가 인증했지만 승인 전이다. 아직 확정하지 않는다
            return ReconcileOutcome.PENDING;
        }

        // ABORTED · EXPIRED · CANCELED — 돈이 움직이지 않았다
        processor.terminateCharge(row, verified.failure(), "EXPIRED".equals(verified.status()));
        log.info("충전을 실패로 확정했다 orderId={} status={}", row.pgOrderId(), verified.status());
        return "EXPIRED".equals(verified.status()) ? ReconcileOutcome.EXPIRED : ReconcileOutcome.FAILED;
    }

    /** 더 진행할 수 없는 상태. 대사가 손대면 안 된다. */
    private static boolean isClosed(PgStatus status) {
        return status != PgStatus.REQUESTED && status != PgStatus.CONFIRMING;
    }
}
