package com.sonchae.payment.mapper;

import com.sonchae.payment.domain.PgTransaction;
import com.sonchae.payment.mapper.dto.ChargeRow;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface PgTransactionMapper {

    /** 거래 시작. 생성된 id 는 transaction.id 에 채워진다. */
    int insert(PgTransaction transaction);

    /**
     * 충전 확정에 필요한 행. <b>소유권을 쿼리 조건으로 넣는다</b> —
     * 조회한 뒤 자바에서 비교하면 빼먹는다. 남의 것이면 애초에 안 찾힌다.
     */
    Optional<ChargeRow> findChargeByOrderId(@Param("pgOrderId") String pgOrderId,
                                            @Param("userId") Long userId);

    /**
     * <b>소유권 검사가 없다. 시스템 경로에서만 쓴다</b> (웹훅·대사).
     * 웹훅과 배치에는 사용자 컨텍스트가 없어서 userId 로 좁힐 수 없다.
     *
     * <p>사용자 요청 경로에서는 {@link #findChargeByOrderId} 를 써야 한다 —
     * 이 메서드를 쓰면 남의 충전을 조작할 수 있다. 이름에 {@code ForSystem} 을 붙인 이유다.
     */
    Optional<ChargeRow> findChargeByOrderIdForSystem(@Param("pgOrderId") String pgOrderId);

    /**
     * 승인을 맡는다. {@code REQUESTED → CONFIRMING} 으로 전이하며 결제키를 저장한다.
     *
     * <p><b>상태 전이 자체가 락이다.</b> 상태를 안 바꾸면 동시 요청 두 건이 같은 조건을
     * 통과해 둘 다 토스를 호출한다 (같은 행이라 유니크 제약은 걸리지 않는다).
     *
     * <p>결제키를 승인 전에 저장하는 이유: 승인 응답이 유실되면 이 값이 유일한 조회 수단이다
     * (주문번호 조회는 우리 키로 호출할 수 없다).
     *
     * @return 적용 행 수. 0 이면 다른 요청이 맡았거나 이미 끝난 거래다
     */
    int claimConfirming(@Param("id") Long id, @Param("pgPaymentKey") String pgPaymentKey);

    /** 승인 기록. 토스가 말한 상태·수단·원문을 그대로 적는다. */
    int markApproved(@Param("id") Long id,
                     @Param("pgStatus") String pgStatus,
                     @Param("pgMethod") String pgMethod,
                     @Param("approvedAt") OffsetDateTime approvedAt,
                     @Param("rawResponse") String rawResponse);

    /**
     * 확정 실패 기록. <b>재시도 불가 응답(4xx)일 때만 호출한다.</b>
     * 결과를 모르는 실패(5xx·타임아웃)를 여기로 보내면 대사 대상에서 빠진다.
     */
    int markFailed(@Param("id") Long id,
                   @Param("failureCode") String failureCode,
                   @Param("failureMessage") String failureMessage);
}
