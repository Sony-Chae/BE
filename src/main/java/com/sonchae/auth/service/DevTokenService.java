package com.sonchae.auth.service;

import com.sonchae.auth.controller.dto.response.DevTokenResponse;
import com.sonchae.global.security.jwt.JwtProvider;
import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import com.sonchae.user.domain.User;
import com.sonchae.user.mapper.UserMapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 부하 테스트용 더미 회원(provider = DUMMY)과 액세스 토큰을 한 번에 만든다. loadtest 프로필 전용.
 * <p>
 * 토큰만 찍어내지 않고 실제 users row 를 만드는 이유: 발급 이력 INSERT 시 user_id 가 실제 회원이어야
 * (coupon_id, user_id) 유니크·조인이 운영과 같은 조건에서 측정된다.
 */
@Profile("loadtest")
@Service
@RequiredArgsConstructor
public class DevTokenService {

    private static final int INSERT_CHUNK_SIZE = 1_000;

    private final UserMapper userMapper;
    private final JwtProvider jwtProvider;

    /** 더미 회원이 count 명보다 적으면 모자란 만큼 만들고, id 순으로 count 명의 토큰을 반환한다. 다시 호출하면 같은 회원을 재사용. */
    @Transactional
    public List<DevTokenResponse> issue(int count) {
        int existing = userMapper.countByProvider(Provider.DUMMY);
        for (int from = existing + 1; from <= count; from += INSERT_CHUNK_SIZE) {
            int to = Math.min(from + INSERT_CHUNK_SIZE - 1, count);
            userMapper.insertAll(dummyUsers(from, to));
        }

        return userMapper.findAllByProvider(Provider.DUMMY, count).stream()
                .map(u -> new DevTokenResponse(u.getId(), jwtProvider.createAccessToken(u.getId(), u.getRole())))
                .toList();
    }

    private List<User> dummyUsers(int from, int to) {
        List<User> users = new ArrayList<>(to - from + 1);
        for (int n = from; n <= to; n++) {
            users.add(User.builder()
                    .provider(Provider.DUMMY)
                    .providerId("loadtest-" + n)
                    .nickname("loadtest-" + n)
                    .role(Role.USER)
                    .build());
        }
        return users;
    }
}
