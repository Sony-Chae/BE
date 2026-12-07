package com.sonchae.coupon.mapper;

import com.sonchae.coupon.domain.Coupon;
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

    // ===== 발급 (PR ② 에서 CouponIssuer 가 사용) =====

    Optional<Coupon> findByIdForUpdate(@Param("id") Long id);

    int increaseIssuedQuantityIfAvailable(@Param("id") Long id);

    int insertHistory(@Param("couponId") Long couponId, @Param("userId") Long userId);
}
