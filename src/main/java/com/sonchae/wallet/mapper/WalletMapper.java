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
     * 잔액 차감. <b>의도적으로 조건부 UPDATE 가 아니다</b> —
     * 서비스가 조회로 검증하고 절대값을 써서 Lost Update 가 재현되게 둔다 (실험 01 의 "전" 상태).
     * 조건부(... WHERE balance >= ?)로 바꾸면 깨지는 것을 보여줄 수 없다.
     */
    int updateBalance(@Param("userId") Long userId, @Param("balance") int balance);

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
