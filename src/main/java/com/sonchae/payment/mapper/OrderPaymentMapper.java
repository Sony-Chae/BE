package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.OrderPayment;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderPaymentMapper {

    /** 시도 기록. 생성된 id 는 payment.id 에 채워진다. */
    int insert(OrderPayment payment);

    int updatePaid(@Param("paymentId") Long paymentId);

    /** 실패 기록. 결제 트랜잭션이 롤백된 뒤 별도 트랜잭션에서 호출된다. */
    int updateFailed(@Param("paymentId") Long paymentId, @Param("failCode") String failCode);

    /**
     * 환불 대상 결제. 주문 1건에 PAID 는 하나뿐이다 (orders 조건부 전이가 보장한다).
     * 환불액은 orders.total_amount 가 아니라 <b>실제로 받은 금액</b>인 이 행의 amount 를 쓴다.
     */
    Optional<OrderPaymentRow> findPaidByOrderId(@Param("orderId") Long orderId);

    /** 환불 완료. 새 행을 만들지 않고 기존 시도의 상태를 바꾼다 — 돈의 흐름은 원장이 담당한다. */
    int updateCanceled(@Param("paymentId") Long paymentId);
}
