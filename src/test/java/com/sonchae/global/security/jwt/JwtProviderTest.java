package com.sonchae.global.security.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.config.JwtConfig;
import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.user.constants.Role;
import io.jsonwebtoken.JwtParser;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

class JwtProviderTest {

    private static final String SECRET = Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes());

    private final JwtProvider provider = providerWith(Duration.ofMinutes(15));

    @Test
    void 액세스_토큰에서_userId와_권한을_꺼낸다() {
        JwtToken token = provider.createToken(7L, Role.ADMIN);

        Authentication auth = provider.getAuthentication(token.accessToken());

        assertThat(auth.getPrincipal()).isEqualTo(7L);
        assertThat(auth.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void 만료된_액세스_토큰은_EXPIRED_코드로_실패한다() {
        // clockSkew(30초)보다 더 과거에 만료되도록 음수 유효기간
        JwtProvider expired = providerWith(Duration.ofMinutes(-5));
        String accessToken = expired.createAccessToken(1L, Role.USER);

        assertThatThrownBy(() -> provider.getAuthentication(accessToken))
                .isInstanceOf(JwtAuthenticationException.class)
                .extracting(e -> ((JwtAuthenticationException) e).getErrorCode())
                .isEqualTo(AuthErrorCode._EXPIRED_ACCESS_TOKEN);
    }

    @Test
    void 리프레시_토큰은_액세스_토큰으로_쓸_수_없다() {
        JwtToken token = provider.createToken(1L, Role.USER);

        assertThatThrownBy(() -> provider.getAuthentication(token.refreshToken()))
                .isInstanceOf(JwtAuthenticationException.class);
        assertThatThrownBy(() -> provider.parseRefreshToken(token.accessToken()))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 같은_시각에_발급해도_리프레시_토큰은_서로_다르다() {
        JwtToken a = provider.createToken(1L, Role.USER);
        JwtToken b = provider.createToken(1L, Role.USER);

        assertThat(provider.parseRefreshToken(a.refreshToken()).tokenId())
                .isNotEqualTo(provider.parseRefreshToken(b.refreshToken()).tokenId());
    }

    @Test
    void 다른_키로_서명된_토큰은_거부한다() {
        String otherSecret = Base64.getEncoder().encodeToString("ffffffffffffffffffffffffffffffff".getBytes());
        JwtProperties otherProps = new JwtProperties(otherSecret, "sonchae", Duration.ofMinutes(15), Duration.ofDays(14), null);
        JwtConfig config = new JwtConfig();
        SecretKey otherKey = config.jwtSigningKey(otherProps);
        JwtProvider other = new JwtProvider(otherKey, config.jwtParser(otherKey, otherProps), otherProps);

        String forged = other.createAccessToken(1L, Role.ADMIN);

        assertThatThrownBy(() -> provider.getAuthentication(forged))
                .isInstanceOf(JwtAuthenticationException.class)
                .extracting(e -> ((JwtAuthenticationException) e).getErrorCode())
                .isEqualTo(AuthErrorCode._INVALID_TOKEN);
    }

    private static JwtProvider providerWith(Duration accessExpiration) {
        JwtProperties props = new JwtProperties(SECRET, "sonchae", accessExpiration, Duration.ofDays(14), null);
        JwtConfig config = new JwtConfig();
        SecretKey key = config.jwtSigningKey(props);
        JwtParser parser = config.jwtParser(key, props);
        return new JwtProvider(key, parser, props);
    }
}
