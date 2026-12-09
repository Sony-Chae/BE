package com.sonchae.dev.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;

/** loadtest 프로필 전용. 실험 데이터를 직접 꽂는다. */
@Mapper
public interface DevSetupMapper {

    /**
     * 더미 회원의 지갑을 주어진 잔액으로 세팅한다 (없으면 만들고, 있으면 덮어쓴다).
     * 원장은 {@link #resetLedgerWithCharge}가 함께 넣는다 — 잔액만 꽂으면 정합성 기준선이 깨진다.
     */
    int upsertWallets(@Param("userCount") Integer userCount, @Param("balance") int balance);

    int deleteLedgerOfDummies(@Param("userCount") Integer userCount);

    /** 세팅한 잔액과 똑같은 금액의 CHARGE 원장을 넣어 balance == Σ ledger 를 성립시킨다. */
    int insertChargeLedger(@Param("userCount") Integer userCount, @Param("balance") int balance);

    int updateStock(@Param("productIds") List<Long> productIds, @Param("quantity") int quantity);
}
