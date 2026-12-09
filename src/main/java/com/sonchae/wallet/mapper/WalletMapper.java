package com.sonchae.wallet.mapper;

import com.sonchae.wallet.domain.WalletLedger;
import com.sonchae.wallet.mapper.dto.WalletLedgerRow;
import com.sonchae.wallet.mapper.dto.WalletRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WalletMapper {

    /**
     * 잔액 차감. 검증과 차감을 한 문장으로 수행한다 (상대 연산 + WHERE 잔액 조건).
     *
     * @return 적용 행 수. 0 이면 잔액이 부족하거나 지갑이 없다 — 호출부가 거절해야 한다
     */
    int deductBalance(@Param("userId") Long userId, @Param("amount") int amount);

    /**
     * 잔액 복구. 증가는 chk_wallet_balance 를 위반할 수 없어 조건이 필요 없다.
     *
     * @return 적용 행 수. 0 이면 지갑이 없다 — 결제한 회원이므로 있어야 한다
     */
    int restoreBalance(@Param("userId") Long userId, @Param("amount") int amount);

    int insertLedger(WalletLedger ledger);

    /** 행이 없으면 empty. 호출부가 잔액 0 으로 취급한다 (조회가 행을 만들지 않는다). */
    Optional<WalletRow> findByUserId(@Param("userId") Long userId);

    /**
     * 원장 한 페이지. 최신순(id DESC)이고 cursorId 가 있으면 그보다 작은 id 만 읽는다.
     * hasNext 판정을 위해 호출부가 size + 1 을 limit 으로 넘긴다.
     */
    List<WalletLedgerRow> findLedgerByUserId(@Param("userId") Long userId,
                                             @Param("cursorId") Long cursorId,
                                             @Param("limit") int limit);
}
