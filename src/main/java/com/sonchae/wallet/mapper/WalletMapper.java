package com.sonchae.wallet.mapper;

import com.sonchae.wallet.mapper.dto.WalletLedgerRow;
import com.sonchae.wallet.mapper.dto.WalletRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WalletMapper {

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
