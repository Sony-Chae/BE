package com.sonchae.coupon.mapper;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.mapper.dto.CouponCursor;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CouponMapper {

    void insert(Coupon coupon);

    Optional<Coupon> findById(@Param("id") Long id);

    /** 만료 안 된 쿠폰을 오픈 시각 순으로 (홈 화면). limit 은 size + 1 */
    List<Coupon> findAllNotExpired(@Param("now") LocalDateTime now,
                                   @Param("cursor") CouponCursor cursor,
                                   @Param("limit") int limit);

    // ===== 발급 (CouponIssuer 가 사용) =====

    /** 애플리케이션이 계산한 값으로 덮어쓴다. findByIdForUpdate 로 잠근 뒤에만 안전하다 */
    int updateIssuedQuantity(@Param("id") Long id, @Param("issuedQuantity") int issuedQuantity);

    Optional<Coupon> findByIdForUpdate(@Param("id") Long id);

    int increaseIssuedQuantityIfAvailable(@Param("id") Long id);

    int insertHistory(CouponHistory history);

    /** 이미 받은 회원 (Redis 관문을 채울 때 사용) */
    List<Long> findIssuedUserIds(@Param("couponId") Long couponId);

    /** loadtest 프로필 전용: 실제 발급 건수 */
    int countHistory(@Param("couponId") Long couponId);
}
