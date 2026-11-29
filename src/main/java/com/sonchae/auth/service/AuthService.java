package com.sonchae.auth.service;

import com.sonchae.auth.kakao.KakaoClient;
import com.sonchae.auth.kakao.KakaoUserInfo;
import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.payload.code.error.UserErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.global.security.jwt.JwtProvider;
import com.sonchae.global.security.jwt.JwtProvider.RefreshTokenClaims;
import com.sonchae.global.security.jwt.JwtToken;
import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import com.sonchae.user.domain.User;
import com.sonchae.user.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private static final int NICKNAME_MAX_LENGTH = 50;

    private final KakaoClient kakaoClient;
    private final UserMapper userMapper;
    private final JwtProvider jwtProvider;
    private final RefreshTokenStore refreshTokenStore;

    /** 카카오 인가 코드로 로그인. 처음 로그인한 회원은 자동 가입. */
    public JwtToken loginWithKakao(String authorizationCode) {
        // 카카오 API 호출 동안 DB 커넥션을 잡고 있지 않도록 트랜잭션 밖에서 호출한다
        KakaoUserInfo kakaoUser = kakaoClient.getUserInfo(authorizationCode);
        User user = findOrCreate(kakaoUser);
        return issueToken(user);
    }

    private User findOrCreate(KakaoUserInfo kakaoUser) {
        String providerId = String.valueOf(kakaoUser.id());
        return userMapper.findByProviderAndProviderId(Provider.KAKAO, providerId)
                .orElseGet(() -> register(kakaoUser, providerId));
    }

    private User register(KakaoUserInfo kakaoUser, String providerId) {
        User user = User.builder()
                .provider(Provider.KAKAO)
                .providerId(providerId)
                .nickname(nicknameOf(kakaoUser, providerId))
                .email(kakaoUser.email())
                .profileImageUrl(kakaoUser.profileImageUrl())
                .role(Role.USER)
                .build();
        try {
            userMapper.insert(user);
            return user;
        } catch (DuplicateKeyException e) {
            // 같은 회원의 첫 로그인이 동시에 두 번 들어와 다른 요청이 먼저 가입시킨 경우
            return userMapper.findByProviderAndProviderId(Provider.KAKAO, providerId).orElseThrow(() -> e);
        }
    }

    private String nicknameOf(KakaoUserInfo kakaoUser, String providerId) {
        String nickname = kakaoUser.nickname();
        if (!StringUtils.hasText(nickname)) {
            return "kakao-" + providerId;
        }
        return nickname.length() > NICKNAME_MAX_LENGTH ? nickname.substring(0, NICKNAME_MAX_LENGTH) : nickname;
    }

    /**
     * 리프레시 토큰 회전(rotation): 쓴 토큰은 지우고 새 토큰을 발급한다.
     * 탈취된 토큰이 재사용되면 Redis 에 없어서 실패한다.
     */
    public JwtToken reissue(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            throw new GeneralException(AuthErrorCode._EMPTY_REFRESH_TOKEN);
        }
        RefreshTokenClaims claims = jwtProvider.parseRefreshToken(refreshToken);

        String storedUserId = refreshTokenStore.consume(claims.tokenId());
        if (storedUserId == null || !storedUserId.equals(String.valueOf(claims.userId()))) {
            throw new GeneralException(AuthErrorCode._INVALID_REFRESH_TOKEN);
        }

        // 권한이 바뀌었을 수 있으므로 role 은 DB 에서 다시 읽는다 (요청 경로가 아니라 재발급 때만)
        User user = userMapper.findById(claims.userId())
                .orElseThrow(() -> new GeneralException(UserErrorCode._USER_NOT_FOUND));
        return issueToken(user);
    }

    /**
     * 리프레시 토큰을 Redis 에서 지운다. 쿠키가 없거나 이미 만료·위조된 토큰이어도 실패시키지 않는다
     * (컨트롤러는 항상 쿠키를 삭제하고 204). 액세스 토큰은 블랙리스트 없이 만료(운영 15분)까지 유효하다.
     */
    public void logout(String refreshToken) {
        if (!StringUtils.hasText(refreshToken)) {
            return;
        }
        try {
            refreshTokenStore.delete(jwtProvider.parseRefreshToken(refreshToken).tokenId());
        } catch (GeneralException e) {
            log.debug("로그아웃: 유효하지 않은 리프레시 토큰 무시 ({})", e.getCode().getCode());
        }
    }

    private JwtToken issueToken(User user) {
        JwtToken token = jwtProvider.createToken(user.getId(), user.getRole());
        refreshTokenStore.save(token.refreshTokenId(), user.getId(), jwtProvider.refreshTokenTtlMillis());
        return token;
    }
}
