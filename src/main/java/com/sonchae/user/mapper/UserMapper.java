package com.sonchae.user.mapper;

import com.sonchae.user.constants.Provider;
import com.sonchae.user.domain.User;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserMapper {

    /** 탈퇴한 회원은 나오지 않는다 */
    Optional<User> findById(@Param("id") Long id);

    Optional<User> findByProviderAndProviderId(@Param("provider") Provider provider,
                                               @Param("providerId") String providerId);

    /** 생성된 PK 는 user.id 에 채워진다. */
    int insert(User user);

    /** 개인정보를 비우고 탈퇴 처리한다. 없거나 이미 탈퇴했으면 0 */
    int withdraw(@Param("id") Long id, @Param("now") LocalDateTime now);

    // ---- loadtest 프로필 /dev/tokens 전용 ----

    int countByProvider(@Param("provider") Provider provider);

    /** 여러 건을 INSERT 한 번으로 넣는다 (rewriteBatchedStatements 와 무관한 multi-row VALUES). */
    int insertAll(@Param("users") List<User> users);

    /** id 오름차순으로 limit 건. id, role 만 채운다. */
    List<User> findAllByProvider(@Param("provider") Provider provider, @Param("limit") int limit);
}
