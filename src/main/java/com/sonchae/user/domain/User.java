package com.sonchae.user.domain;

import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class User {
    private Long id;
    private Provider provider;
    private String providerId;
    private String nickname;
    private String email;
    private String profileImageUrl;
    private Role role;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** 카카오 로그인으로 처음 가입하는 일반 회원 */
    public static User createKakaoUser(String providerId, String nickname, String email, String profileImageUrl) {
        return User.builder()
                .provider(Provider.KAKAO)
                .providerId(providerId)
                .nickname(nickname)
                .email(email)
                .profileImageUrl(profileImageUrl)
                .role(Role.USER)
                .build();
    }

    /** 부하 테스트용 더미 회원 (loadtest 프로필 전용) */
    public static User createDummyUser(String providerId) {
        return User.builder()
                .provider(Provider.DUMMY)
                .providerId(providerId)
                .nickname(providerId)
                .role(Role.USER)
                .build();
    }
}
