package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.OrderPayment;
import com.sonchae.payment.mapper.dto.OrderPaymentRow;
import com.sonchae.payment.mapper.dto.PgPaymentRow;
import java.util.List;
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

    /**
     * 토스 바로결제 확정 대상. <b>소유권을 쿼리 조건으로 넣는다</b> —
     * 조회 후 자바에서 비교하면 빼먹는다. 남의 것이면 애초에 안 찾힌다 (403 이 아니라 404).
     *
     * <p>주문 1건에 시도가 여러 건 쌓이므로 <b>가장 최근 TOSS 시도</b>를 본다.
     */
    Optional<PgPaymentRow> findPgPaymentByOrderId(@Param("orderId") Long orderId,
                                                  @Param("userId") Long userId);

    /**
     * <b>소유권 검사가 없다. 시스템 경로에서만 쓴다</b> (웹훅·대사).
     * 사용자 요청 경로에서는 {@link #findPgPaymentByOrderId} 를 써야 한다.
     */
    Optional<PgPaymentRow> findPgPaymentByPgTransactionId(@Param("pgTransactionId") Long pgTransactionId);

    /**
     * <b>진행 중인</b> 외부 결제 전체. 승인 전 취소가 이것들을 모두 끝내야 한다.
     *
     * <p>한 건이 아니라 목록인 이유: 결제 시작은 주문이 PENDING 인 동안 여러 번 가능하다.
     * 사용자가 결제 버튼을 두 번 누르면 거래가 둘 생기고 재고도 두 번 점유된다.
     * 취소가 최근 한 건만 끝내면 나머지 점유가 남는다.
     *
     * <p>소유권 검사가 없다 — 호출부가 주문 소유권을 이미 확인한 뒤에 쓴다.
     */
    List<PgPaymentRow> findInFlightPgPaymentsByOrderId(@Param("orderId") Long orderId);
}
