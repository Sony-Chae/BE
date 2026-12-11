package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.WalletCharge;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface WalletChargeMapper {

    /** 충전 시도 기록. 생성된 id 는 charge.id 에 채워진다. */
    int insert(WalletCharge charge);

    /**
     * 잔액 반영 완료. 진행 상태가 아니라 <b>반영 여부</b>만 바꾼다
     * (승인 진행은 pg_transaction.status 가 들고 있다).
     */
    int markDone(@Param("chargeId") Long chargeId);

    /** 반영되지 않고 끝났다. */
    int markFailed(@Param("chargeId") Long chargeId);
}
