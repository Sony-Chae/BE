package com.sonchae.payment.service;

import com.sonchae.global.payload.code.error.ChargeErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.payment.domain.PgTransaction;
import com.sonchae.payment.mapper.dto.ChargeRow;
import com.sonchae.payment.toss.TossError;
import com.sonchae.payment.toss.TossPaymentResponse;
import com.sonchae.wallet.service.WalletService;
import java.util.Optional;
import com.sonchae.payment.domain.WalletCharge;
import com.sonchae.payment.mapper.PgTransactionMapper;
import com.sonchae.payment.mapper.WalletChargeMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 충전의 각 트랜잭션 경계. {@link ChargeService} 가 트랜잭션 밖에서 순서대로 호출한다.
 *
 * <p>클래스를 나눈 이유는 self-invocation 이다 — 같은 클래스 안에서 호출하면 프록시를
 * 거치지 않아 {@code @Transactional} 이 걸리지 않는다 ({@code PaymentProcessor} 와 같다).
 *
 * <p><b>외부 호출은 여기 들어오지 않는다.</b> 트랜잭션 안에서 토스를 부르면 외부 지연만큼
 * DB 커넥션을 쥔다 (풀이 10개다).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChargeProcessor {

    /**
     * 트랜잭션 상한(초). 결제와 같은 값으로 둔다 — <b>초기 추정치</b>이고 k6 로 조정한다.
     * 상한이 없으면 문장마다 락을 기다려(MyBatis {@code default-statement-timeout: 5})
     * 한 요청이 수십 초간 커넥션을 쥔다.
     */
    private static final int TX_TIMEOUT_SECONDS = 3;

    private final PgTransactionMapper pgTransactionMapper;
    private final WalletChargeMapper walletChargeMapper;
    private final WalletService walletService;

    /**
     * TX1 — 결제창을 띄우기 전에 거래를 먼저 적는다.
     *
     * <p>두 INSERT 가 <b>같이 성립하거나 같이 롤백</b>돼야 한다.
     * {@code pg_transaction} 만 남으면 충전 없는 고아 거래가 되어, 대사가 그 승인을
     * 어느 지갑에 반영할지 알 수 없다.
     *
     * <p>중복 호출을 막지 않는다 — 결제창을 안 띄운 시도는 돈이 움직이지 않았고,
     * 대사가 {@code EXPIRED} 로 정리한다. 막는 비용이 버려두는 비용보다 크다.
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public PgTransaction start(Long userId, int amount) {
        PgTransaction transaction = PgTransaction.startWalletCharge(amount);
        pgTransactionMapper.insert(transaction);

        walletChargeMapper.insert(WalletCharge.start(userId, transaction.getId(), amount));
        return transaction;
    }

    /** 소유권을 쿼리 조건으로 확인한다. 남의 것이면 애초에 안 찾힌다 (403 이 아니라 404). */
    @Transactional(readOnly = true)
    public Optional<ChargeRow> findCharge(Long userId, String orderId) {
        return pgTransactionMapper.findChargeByOrderId(orderId, userId);
    }

    /**
     * <b>소유권 검사가 없다.</b> 웹훅·대사에는 사용자 컨텍스트가 없어서 userId 로 좁힐 수 없다.
     * 사용자 요청 경로에서는 {@link #findCharge} 를 써야 한다.
     */
    @Transactional(readOnly = true)
    public Optional<ChargeRow> findChargeForSystem(String orderId) {
        return pgTransactionMapper.findChargeByOrderIdForSystem(orderId);
    }

    /**
     * 승인을 맡는다. <b>외부 호출 전에 커밋한다</b> —
     * 동시 요청 중 하나만 토스를 부르게 하고, 결제키를 미리 저장해 복구 수단을 확보한다.
     *
     * @return 맡았으면 true. false 면 다른 요청이 진행 중이거나 이미 끝난 거래다
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean claim(Long pgTransactionId, String paymentKey) {
        return pgTransactionMapper.claimConfirming(pgTransactionId, paymentKey) == 1;
    }

    /**
     * TX2 — 승인 반영. <b>들은 사실과 잔액 반영을 한 트랜잭션에 묶는다</b>(통합 선택).
     *
     * <p>통합의 비용: 실패하면 "토스가 승인했다고 들었다" 는 사실까지 롤백돼
     * {@code CONFIRMING} 으로 남고, 복구에 외부 조회가 한 번 필요하다.
     * 결제키는 {@link #claim} 에서 이미 저장했으므로 조회는 가능하다.
     * 나중에 쪼개면 "승인됨 + 원장 없음" 상태로 식별돼 우리 DB 만 보고 복구된다.
     *
     * <p>이중 적립은 여기서 막지 않는다 —
     * {@code uk_ledger_ref ('WALLET_CHARGE', chargeId, 'CHARGE')} 가 DB 에서 막는다.
     *
     * @return 충전 후 잔액
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public int apply(ChargeRow row, TossPaymentResponse payment) {
        if (pgTransactionMapper.markApproved(row.pgTransactionId(), payment.status(),
                payment.method(), payment.approvedAt(), payment.rawBody()) != 1) {
            // 읽고 나서 쓰기 사이에 다른 쪽이 상태를 확정했다. 잔액 반영까지 멈춘다 —
            // 거래는 FAILED 인데 잔액은 늘어난 상태를 만들지 않는다
            log.error("승인을 반영할 수 없다. 이미 확정된 거래다 chargeId={} pgTransactionId={}",
                    row.chargeId(), row.pgTransactionId());
            throw new GeneralException(ChargeErrorCode._NOT_CONFIRMABLE);
        }
        walletChargeMapper.markDone(row.chargeId());
        return walletService.creditForCharge(row.userId(), row.amount(), row.chargeId());
    }


    /** 이미 반영된 충전의 현재 잔액. 멱등 응답에 쓴다. */
    @Transactional(readOnly = true)
    public int currentBalance(Long userId) {
        return walletService.getWallet(userId).balance();
    }

    /**
     * 확정 실패·만료 처리. 충전은 되돌릴 자원이 없다 (잔액에 반영된 적이 없다).
     *
     * <p><b>terminate — 승인 전에 거래를 끝낸다.</b> 돈이 움직이지 않았으므로 되돌릴 돈이 없고,
     * 원장에 아무것도 쓰지 않는다. 승인 후 취소는 {@code cancel} 쪽이고
     * 그쪽은 돈을 돌려주며 원장에 REFUND 를 남긴다 ({@code OrderCancelService}).
     *
     * <pre>
     * terminate   승인 전 종료   돈이 안 움직였다  →  자원만 푼다. 원장에 안 쓴다
     * cancel      승인 후 취소   돈이 움직였다    →  환불 + 자원 복구. 원장에 REFUND
     * </pre>
     *
     * <p><b>충전 실패라는 사건의 유일한 처리 지점이다.</b> confirm 4xx 거절·대사 확정·
     * 웹훅이 모두 여기로 온다.
     *
     * <p>재시도 불가 응답(4xx)이거나 토스가 확정해준 뒤에만 부른다 —
     * 결과를 모르는 실패(5xx·타임아웃)를 여기로 보내면 대사 대상에서 빠진다.
     *
     * @param expired true 면 {@code EXPIRED}, false 면 {@code FAILED}
     * @return 이 호출이 전이를 맡았는가
     */
    @Transactional(timeout = TX_TIMEOUT_SECONDS)
    public boolean terminateCharge(ChargeRow row, TossError error, boolean expired) {
        int applied = expired
                ? pgTransactionMapper.markExpired(row.pgTransactionId())
                : pgTransactionMapper.markFailed(row.pgTransactionId(),
                        error == null ? null : error.code(),
                        error == null ? null : error.message());
        if (applied == 0) {
            return false;
        }
        walletChargeMapper.markFailed(row.chargeId());
        return true;
    }
}
