package com.sonchae.notification.mapper;

import com.sonchae.notification.mapper.dto.RestockTargetRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface RestockSubscriptionMapper {

    /** 이미 신청했으면 uk_restock_subscription 위반 (DuplicateKeyException) */
    int insert(@Param("userId") Long userId, @Param("productId") Long productId);

    boolean exists(@Param("userId") Long userId, @Param("productId") Long productId);

    int delete(@Param("userId") Long userId, @Param("productId") Long productId);

    /** 신청자 중 알림을 켜 둔 회원 */
    List<RestockTargetRow> findTargets(@Param("productId") Long productId);

    int deleteByProductId(@Param("productId") Long productId);

    /** 회원 탈퇴 시 전부 삭제. */
    int deleteByUserId(@Param("userId") Long userId);
}
