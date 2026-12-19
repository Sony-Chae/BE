package com.sonchae.allergen.mapper;

import com.sonchae.allergen.domain.Allergen;
import java.util.Collection;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserAllergenMapper {

    /** 회원이 저장한 알레르기 (id 순) */
    List<Allergen> findAllergensByUserId(@Param("userId") Long userId);

    int deleteByUserId(@Param("userId") Long userId);

    int insertAll(@Param("userId") Long userId, @Param("allergenIds") Collection<Long> allergenIds);
}
