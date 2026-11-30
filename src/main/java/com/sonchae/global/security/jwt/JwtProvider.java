package com.sonchae.global.security.jwt;

import com.sonchae.global.payload.code.error.AuthErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.user.constants.Role;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import javax.crypto.SecretKey;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * 토큰 발급과 검증. 검증은 서명·만료·issuer·claim 만 확인하고 Redis/DB 는 조회하지 않는다.
 * (부하 테스트에서 인증 비용이 재고 차감 측정값에 섞이지 않게 하기 위함)
 */
@Component
@RequiredArgsConstructor
public class JwtProvider {

    private static final String ROLE_KEY = "role";
    private static final String TYPE_KEY = "type";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";
    private static final String ROLE_PREFIX = "ROLE_";

    private final SecretKey jwtSigningKey;
    private final JwtParser jwtParser;
    private final JwtProperties properties;

    public JwtToken createToken(Long userId, Role role) {
        long now = System.currentTimeMillis();
        String refreshTokenId = UUID.randomUUID().toString();
        return new JwtToken(buildAccessToken(userId, role, now), buildRefreshToken(userId, refreshTokenId, now),
                refreshTokenId);
    }

    public String createAccessToken(Long userId, Role role) {
        return buildAccessToken(userId, role, System.currentTimeMillis());
    }

    private String buildAccessToken(Long userId, Role role, long now) {
        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(String.valueOf(userId))
                .claim(ROLE_KEY, role.name())
                .claim(TYPE_KEY, TYPE_ACCESS)
                .issuedAt(new Date(now))
                .expiration(new Date(now + properties.accessTokenExpiration().toMillis()))
                .signWith(jwtSigningKey, Jwts.SIG.HS256)
                .compact();
    }

    /** jti 를 넣어 같은 시각에 발급해도 토큰이 겹치지 않게 하고, Redis 에는 jti 로 저장한다. */
    private String buildRefreshToken(Long userId, String tokenId, long now) {
        return Jwts.builder()
                .id(tokenId)
                .issuer(properties.issuer())
                .subject(String.valueOf(userId))
                .claim(TYPE_KEY, TYPE_REFRESH)
                .issuedAt(new Date(now))
                .expiration(new Date(now + properties.refreshTokenExpiration().toMillis()))
                .signWith(jwtSigningKey, Jwts.SIG.HS256)
                .compact();
    }

    /** 액세스 토큰 → Authentication. principal 은 userId(Long), 권한은 ROLE_{role}. */
    public Authentication getAuthentication(String accessToken) {
        Claims claims;
        try {
            claims = jwtParser.parseSignedClaims(accessToken).getPayload();
        } catch (ExpiredJwtException e) {
            throw new JwtAuthenticationException(AuthErrorCode._EXPIRED_ACCESS_TOKEN, e);
        } catch (JwtException | IllegalArgumentException e) {
            throw new JwtAuthenticationException(AuthErrorCode._INVALID_TOKEN, e);
        }

        if (!TYPE_ACCESS.equals(claims.get(TYPE_KEY))) {
            throw new JwtAuthenticationException(AuthErrorCode._INVALID_TOKEN);
        }

        Long userId = parseUserId(claims);
        Role role = parseRole(claims);
        List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority(ROLE_PREFIX + role.name()));
        return new UsernamePasswordAuthenticationToken(userId, null, authorities);
    }

    /** 리프레시 토큰 검증. 컨트롤러 요청 body 로 들어오므로 GeneralException 으로 던진다. */
    public RefreshTokenClaims parseRefreshToken(String refreshToken) {
        Claims claims;
        try {
            claims = jwtParser.parseSignedClaims(refreshToken).getPayload();
        } catch (ExpiredJwtException e) {
            throw new GeneralException(AuthErrorCode._EXPIRED_REFRESH_TOKEN, e);
        } catch (JwtException | IllegalArgumentException e) {
            throw new GeneralException(AuthErrorCode._INVALID_REFRESH_TOKEN, e);
        }

        if (!TYPE_REFRESH.equals(claims.get(TYPE_KEY)) || claims.getId() == null) {
            throw new GeneralException(AuthErrorCode._INVALID_REFRESH_TOKEN);
        }
        try {
            return new RefreshTokenClaims(Long.valueOf(claims.getSubject()), claims.getId(),
                    claims.getExpiration().getTime() - System.currentTimeMillis());
        } catch (NumberFormatException e) {
            throw new GeneralException(AuthErrorCode._INVALID_REFRESH_TOKEN, e);
        }
    }

    public long refreshTokenTtlMillis() {
        return properties.refreshTokenExpiration().toMillis();
    }

    private Long parseUserId(Claims claims) {
        try {
            return Long.valueOf(claims.getSubject());
        } catch (NumberFormatException e) {
            throw new JwtAuthenticationException(AuthErrorCode._INVALID_TOKEN, e);
        }
    }

    private Role parseRole(Claims claims) {
        try {
            return Role.valueOf(String.valueOf(claims.get(ROLE_KEY)));
        } catch (IllegalArgumentException e) {
            throw new JwtAuthenticationException(AuthErrorCode._INVALID_TOKEN, e);
        }
    }

    public record RefreshTokenClaims(Long userId, String tokenId, long remainingMillis) {
    }
}
