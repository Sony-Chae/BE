package com.sonchae.notification.mapper;

import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface NotificationSettingMapper {

    /** 한 번도 바꾸지 않은 회원은 비어 있다 (켜짐으로 본다) */
    Optional<Boolean> findEnabled(@Param("userId") Long userId);

    int upsert(@Param("userId") Long userId, @Param("enabled") boolean enabled);

    /** 회원 탈퇴 시 전부 삭제. */
    int deleteByUserId(@Param("userId") Long userId);
}
