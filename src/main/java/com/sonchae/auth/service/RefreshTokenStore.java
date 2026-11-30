package com.sonchae.auth.service;

import java.time.Duration;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 리프레시 토큰 화이트리스트. key = auth:refresh:{jti}, value = userId, TTL = 토큰 유효기간.
 * 요청 경로(필터)에서는 쓰지 않고 로그인·재발급·로그아웃에서만 접근한다.
 */
@Component
@RequiredArgsConstructor
public class RefreshTokenStore {

    private static final String KEY_PREFIX = "auth:refresh:";

    private final StringRedisTemplate redisTemplate;

    public void save(String tokenId, Long userId, long ttlMillis) {
        redisTemplate.opsForValue().set(KEY_PREFIX + tokenId, String.valueOf(userId), Duration.ofMillis(ttlMillis));
    }

    /**
     * GETDEL 로 꺼내면서 지운다. 같은 리프레시 토큰으로 재발급이 동시에 두 번 와도 한 번만 성공한다.
     * @return 저장된 userId, 없으면(이미 사용·로그아웃·만료) null
     */
    public String consume(String tokenId) {
        return redisTemplate.opsForValue().getAndDelete(KEY_PREFIX + tokenId);
    }

    public void delete(String tokenId) {
        redisTemplate.delete(KEY_PREFIX + tokenId);
    }
}
