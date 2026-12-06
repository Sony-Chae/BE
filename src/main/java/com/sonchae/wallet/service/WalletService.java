package com.sonchae.wallet.service;

import com.sonchae.global.common.CursorResponse;
import com.sonchae.wallet.controller.dto.request.LedgerListRequest;
import com.sonchae.wallet.controller.dto.response.LedgerResponse;
import com.sonchae.wallet.controller.dto.response.WalletResponse;
import com.sonchae.wallet.mapper.WalletMapper;
import com.sonchae.wallet.mapper.dto.LedgerCursor;
import com.sonchae.wallet.mapper.dto.WalletLedgerRow;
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
