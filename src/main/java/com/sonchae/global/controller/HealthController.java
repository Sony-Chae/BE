package com.sonchae.global.controller;

import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 초기 세팅 확인용: Redis 연결 체크 */
@RestController
@RequiredArgsConstructor
public class HealthController {

    private final StringRedisTemplate redisTemplate;

    @GetMapping("/ping")
    public ResponseEntity<Map<String, String>> ping() {
        String redis = redisTemplate.getConnectionFactory().getConnection().ping();
        return ResponseEntity.ok(Map.of("redis", String.valueOf(redis)));
    }
}
