package com.sonchae.allergen.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserDietMapper {

    /** 저장한 적 없으면 null */
    Boolean findLowCalorie(@Param("userId") Long userId);

    int upsert(@Param("userId") Long userId, @Param("lowCalorie") boolean lowCalorie);

    /** 회원 탈퇴 시 전부 삭제. */
    int deleteByUserId(@Param("userId") Long userId);
}
