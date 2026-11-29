package com.sonchae.user.mapper;

import com.sonchae.user.constants.Provider;
import com.sonchae.user.domain.User;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

    Optional<User> findById(@Param("id") Long id);

    Optional<User> findByProviderAndProviderId(@Param("provider") Provider provider,
                                               @Param("providerId") String providerId);

    /** 생성된 PK 는 user.id 에 채워진다. */
    int insert(User user);
}
