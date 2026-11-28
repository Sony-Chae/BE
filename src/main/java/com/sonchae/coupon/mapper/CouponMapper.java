package com.sonchae.coupon.mapper;

import com.sonchae.coupon.domain.Coupon;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CouponMapper {

    Optional<Coupon> findById(@Param("id") Long id);

    Optional<Coupon> findByIdForUpdate(@Param("id") Long id);

    int increaseIssuedQuantityIfAvailable(@Param("id") Long id);

    int insertHistory(@Param("couponId") Long couponId, @Param("userId") Long userId);
}
