package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.PgTransaction;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface PgTransactionMapper {

    /** 거래 시작. 생성된 id 는 transaction.id 에 채워진다. */
    int insert(PgTransaction transaction);
}
