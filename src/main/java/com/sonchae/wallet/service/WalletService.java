package com.sonchae.wallet.service;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.WalletErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.wallet.controller.dto.request.LedgerListRequest;
import com.sonchae.wallet.controller.dto.response.LedgerResponse;
import com.sonchae.wallet.controller.dto.response.WalletResponse;
import com.sonchae.wallet.domain.WalletLedger;
import com.sonchae.wallet.mapper.WalletMapper;
import com.sonchae.wallet.mapper.dto.LedgerCursor;
import com.sonchae.wallet.mapper.dto.WalletLedgerRow;
import com.sonchae.wallet.mapper.dto.WalletRow;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 지갑 조회. 잔액은 <b>원장 합계의 스냅샷</b>이고, 원장은 <b>잔액이 변한 사건만</b> 담는다.
 *
 * <pre>
 * wallet.balance  ==  Σ wallet_ledger.amount      이 등식이 깨지면 돈이 사라지거나 생긴 것이다
 * </pre>
 *
 * 이 등식을 검증하는 것이 결제 정합성 실험의 핵심 판정 기준이다.
 *
 * <p>조회는 지갑 행을 만들지 않는다. 행이 없는 회원은 잔액 0 으로 응답한다 —
 * GET 이 INSERT 를 하면 새로고침·프리페치가 데이터를 바꾼다.
 */
@Service
@RequiredArgsConstructor
public class WalletService {

    private final WalletMapper walletMapper;

    /**
     * 잔액을 차감하고 원장에 기록한다. <b>결제 트랜잭션 안에서 호출된다</b> (별도 트랜잭션을 열지 않는다).
     *
     * <p>조건부 UPDATE 로 <b>검증과 차감을 한 문장</b>에 수행한다. 적용 행이 0 이면
     * 잔액이 부족하거나 지갑이 없는 것이고, 둘 다 "낼 수 없다" 로 같은 응답이다
     * (지갑이 없으면 잔액 0 이므로).
     *
     * <p>SELECT 로 검증한 뒤 절대값을 쓰면 동시 결제에서 두 요청이 같은 잔액을 읽고
     * 각자 계산한 값을 덮어써 chk_wallet_balance 를 통과하면서 돈이 생긴다 (Lost Update).
     * 그래서 상대 연산 + WHERE 조건이 필요하다.
     *
     * <p>차감 후 잔액은 UPDATE 다음에 다시 읽는다 — 같은 트랜잭션 안이라 내가 쓴 값이 보인다.
     *
     * @return 차감 후 잔액
     */
    @Transactional
    public int deductForOrder(Long userId, int amount, Long orderId) {
        if (walletMapper.deductBalance(userId, amount) == 0) {
            throw new GeneralException(WalletErrorCode._INSUFFICIENT_BALANCE);
        }

        int balanceAfter = walletMapper.findByUserId(userId)
                .map(WalletRow::balance)
                .orElseThrow(() -> new GeneralException(WalletErrorCode._INSUFFICIENT_BALANCE));

        walletMapper.insertLedger(WalletLedger.payment(userId, amount, balanceAfter, orderId));
        return balanceAfter;
    }

    /**
     * 환불로 잔액을 복구하고 REFUND 원장을 남긴다. 환불 트랜잭션 안에서 호출된다.
     *
     * <p>복구는 조건부로 두지 않는다 — 증가는 chk_wallet_balance 를 위반할 수 없다.
     * 이중 환불은 orders 조건부 전이와 uk_ledger_ref 가 막는다 (여기가 방어선이 아니다).
     *
     * @return 복구 후 잔액
     */
    @Transactional
    public int restoreForOrder(Long userId, int amount, Long orderId) {
        if (walletMapper.restoreBalance(userId, amount) == 0) {
            // 결제한 회원이므로 지갑이 있어야 한다. 없으면 데이터가 깨진 것이다
            throw new GeneralException(WalletErrorCode._INSUFFICIENT_BALANCE);
        }

        int balanceAfter = walletMapper.findByUserId(userId)
                .map(WalletRow::balance)
                .orElseThrow(() -> new GeneralException(WalletErrorCode._INSUFFICIENT_BALANCE));

        walletMapper.insertLedger(WalletLedger.refund(userId, amount, balanceAfter, orderId));
        return balanceAfter;
    }

    /**
     * 충전으로 잔액을 늘리고 CHARGE 원장을 남긴다. 충전 확정 트랜잭션 안에서 호출된다.
     *
     * <p><b>지갑 행이 없으면 만든다.</b> 조회가 행을 만들지 않으므로 첫 충전 시점에 행이 없다.
     * upsert 한 문장으로 두는 이유는 조회 후 분기하면 동시 첫 충전 두 건이 둘 다 INSERT 를
     * 시도해 하나가 깨지기 때문이다.
     *
     * <p>이중 적립은 여기서 막지 않는다 —
     * {@code uk_ledger_ref ('WALLET_CHARGE', chargeId, 'CHARGE')} 가 DB 에서 막는다.
     * confirm·웹훅·대사가 같은 충전을 각각 반영하려 해도 원장은 한 줄이다.
     *
     * @return 충전 후 잔액
     */
    @Transactional
    public int creditForCharge(Long userId, int amount, Long chargeId) {
        walletMapper.creditBalance(userId, amount);

        int balanceAfter = walletMapper.findByUserId(userId)
                .map(WalletRow::balance)
                .orElseThrow(() -> new GeneralException(WalletErrorCode._INSUFFICIENT_BALANCE));

        walletMapper.insertLedger(WalletLedger.charge(userId, amount, balanceAfter, chargeId));
        return balanceAfter;
    }

    @Transactional(readOnly = true)
    public WalletResponse getWallet(Long userId) {
        return walletMapper.findByUserId(userId)
                .map(WalletResponse::from)
                .orElseGet(WalletResponse::empty);
    }

    @Transactional(readOnly = true)
    public CursorResponse<LedgerResponse> getLedger(Long userId, LedgerListRequest request) {
        Long cursorId = request.cursor() == null ? null : LedgerCursor.decode(request.cursor()).id();

        // hasNext 판정을 위해 한 건 더 읽는다
        List<WalletLedgerRow> rows = walletMapper.findLedgerByUserId(userId, cursorId, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<WalletLedgerRow> page = hasNext ? rows.subList(0, request.size()) : rows;

        String nextCursor = hasNext ? LedgerCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(page.stream().map(LedgerResponse::from).toList(), nextCursor);
    }
}
