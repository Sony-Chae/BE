package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.WalletCharge;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface WalletChargeMapper {

    /** 충전 시도 기록. 생성된 id 는 charge.id 에 채워진다. */
    int insert(WalletCharge charge);
}
