package com.sonchae.auth.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.auth.kakao.KakaoClient;
import com.sonchae.auth.kakao.KakaoUserInfo;
import com.sonchae.global.config.JwtConfig;
import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.global.security.jwt.JwtProperties;
import com.sonchae.global.security.jwt.JwtProvider;
import com.sonchae.global.security.jwt.JwtToken;
import com.sonchae.user.constants.Provider;
import com.sonchae.user.constants.Role;
import com.sonchae.user.domain.User;
import com.sonchae.user.mapper.UserMapper;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;

class AuthServiceTest {

    private final KakaoClient kakaoClient = mock(KakaoClient.class);
    private final UserMapper userMapper = mock(UserMapper.class);
    private final RefreshTokenStore refreshTokenStore = mock(RefreshTokenStore.class);
    private final JwtProvider jwtProvider = jwtProvider();
    private final AuthService authService = new AuthService(kakaoClient, userMapper, jwtProvider, refreshTokenStore);

    private final User user = User.builder().id(1L).provider(Provider.KAKAO).providerId("123").role(Role.USER).build();

    @Test
    void 재발급하면_쓴_토큰은_소모되고_새_리프레시_토큰이_저장된다() {
        JwtToken old = jwtProvider.createToken(1L, Role.USER);
        given(refreshTokenStore.consume(old.refreshTokenId())).willReturn("1");
        given(userMapper.findById(1L)).willReturn(Optional.of(user));

        JwtToken reissued = authService.reissue(old.refreshToken());

        String newTokenId = jwtProvider.parseRefreshToken(reissued.refreshToken()).tokenId();
        assertThat(newTokenId).isNotEqualTo(old.refreshTokenId());
        verify(refreshTokenStore).save(eq(newTokenId), eq(1L), anyLong());
    }

    @Test
    void 이미_사용했거나_로그아웃한_리프레시_토큰은_재발급할_수_없다() {
        JwtToken old = jwtProvider.createToken(1L, Role.USER);
        given(refreshTokenStore.consume(old.refreshTokenId())).willReturn(null);

        assertThatThrownBy(() -> authService.reissue(old.refreshToken()))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(AuthErrorCode._INVALID_REFRESH_TOKEN);
        verify(refreshTokenStore, never()).save(anyString(), anyLong(), anyLong());
    }

    @Test
    void 탈퇴한_회원의_리프레시_토큰은_재발급할_수_없다() {
        JwtToken old = jwtProvider.createToken(1L, Role.USER);
        given(refreshTokenStore.consume(old.refreshTokenId())).willReturn("1");
        given(userMapper.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> authService.reissue(old.refreshToken()))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(AuthErrorCode._INVALID_REFRESH_TOKEN);
        verify(refreshTokenStore, never()).save(anyString(), anyLong(), anyLong());
    }

    @Test
    void 쿠키가_없으면_재발급은_EMPTY_REFRESH_TOKEN() {
        assertThatThrownBy(() -> authService.reissue(null))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(AuthErrorCode._EMPTY_REFRESH_TOKEN);
    }

    @Test
    void 로그아웃은_쿠키가_없거나_위조된_토큰이어도_실패하지_않는다() {
        authService.logout(null);
        authService.logout("forged.token.value");

        verify(refreshTokenStore, never()).delete(anyString());
    }

    @Test
    void 로그아웃하면_Redis_의_리프레시_토큰을_지운다() {
        JwtToken token = jwtProvider.createToken(1L, Role.USER);

        authService.logout(token.refreshToken());

        verify(refreshTokenStore).delete(token.refreshTokenId());
    }

    @Test
    void 첫_카카오_로그인은_회원을_만들고_닉네임이_없으면_기본값을_쓴다() {
        given(kakaoClient.getUserInfo("code")).willReturn(new KakaoUserInfo(123L, null));
        given(userMapper.findByProviderAndProviderId(Provider.KAKAO, "123")).willReturn(Optional.empty());

        authService.loginWithKakao("code");

        verify(userMapper).insert(org.mockito.ArgumentMatchers.argThat(u ->
                u.getNickname().equals("kakao-123") && u.getRole() == Role.USER && u.getEmail() == null));
    }

    @Test
    void 첫_로그인이_동시에_들어와_중복키가_나면_먼저_가입된_회원으로_로그인한다() {
        given(kakaoClient.getUserInfo("code")).willReturn(new KakaoUserInfo(123L, null));
        given(userMapper.findByProviderAndProviderId(Provider.KAKAO, "123"))
                .willReturn(Optional.empty())
                .willReturn(Optional.of(user));
        given(userMapper.insert(any())).willThrow(new DuplicateKeyException("uk_users_provider"));

        JwtToken response = authService.loginWithKakao("code");

        assertThat(jwtProvider.getAuthentication(response.accessToken()).getPrincipal()).isEqualTo(1L);
    }

    private static JwtProvider jwtProvider() {
        String secret = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());
        JwtProperties props = new JwtProperties(secret, "sonchae", Duration.ofMinutes(15), Duration.ofDays(14), null);
        JwtConfig config = new JwtConfig();
        SecretKey key = config.jwtSigningKey(props);
        return new JwtProvider(key, config.jwtParser(key, props), props);
    }
}
