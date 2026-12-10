package com.sonchae.payment.service;

import com.sonchae.payment.domain.PgTransaction;
import com.sonchae.payment.domain.WalletCharge;
import com.sonchae.payment.mapper.PgTransactionMapper;
import com.sonchae.payment.mapper.WalletChargeMapper;
import lombok.RequiredArgsConstructor;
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
}
