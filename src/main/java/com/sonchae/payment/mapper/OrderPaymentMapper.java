package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.OrderPayment;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderPaymentMapper {

    /** 시도 기록. 생성된 id 는 payment.id 에 채워진다. */
    int insert(OrderPayment payment);

    int updatePaid(@Param("paymentId") Long paymentId);

    /** 실패 기록. 결제 트랜잭션이 롤백된 뒤 별도 트랜잭션에서 호출된다. */
    int updateFailed(@Param("paymentId") Long paymentId, @Param("failCode") String failCode);
}
