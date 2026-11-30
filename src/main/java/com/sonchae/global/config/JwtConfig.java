package com.sonchae.global.config;

import com.sonchae.global.security.jwt.JwtProperties;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class JwtConfig {

    @Bean
    public SecretKey jwtSigningKey(JwtProperties properties) {
        byte[] decoded = Decoders.BASE64.decode(properties.secret());
        if (decoded.length < 32) {
            throw new IllegalStateException("JWT_SECRET 은 디코딩 후 32바이트 이상이어야 합니다. 현재 " + decoded.length + "바이트");
        }
        return Keys.hmacShaKeyFor(decoded);
    }

    /** 파서는 thread-safe 라 요청마다 만들지 않고 빈 하나를 공유한다. */
    @Bean
    public JwtParser jwtParser(SecretKey jwtSigningKey, JwtProperties properties) {
        return Jwts.parser()
                .verifyWith(jwtSigningKey)
                .requireIssuer(properties.issuer())
                .clockSkewSeconds(30)
                .build();
    }
}
