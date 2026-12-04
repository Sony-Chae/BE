package com.sonchae.search.service;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations.TypedTuple;
import org.springframework.stereotype.Component;

/**
 * 회원별 최근 검색어. key = search:recent:{userId} (ZSET), member = 검색어, score = 검색 시각(epoch ms).
 * 같은 검색어를 다시 넣으면 score 만 갱신돼 맨 앞으로 올라간다 (중복 없음).
 * MAX_SIZE 를 넘으면 오래된 것부터 지우고, 마지막 검색 후 TTL 이 지나면 키째 만료된다.
 */
@Component
@RequiredArgsConstructor
public class RecentSearchStore {

    static final int MAX_SIZE = 6;
    private static final Duration TTL = Duration.ofDays(30);
    private static final String KEY_PREFIX = "search:recent:";

    private final StringRedisTemplate redisTemplate;

    public void add(Long userId, String keyword, long searchedAtMillis) {
        String key = key(userId);
        redisTemplate.opsForZSet().add(key, keyword, searchedAtMillis);
        // 점수 오름차순 0 ~ -(MAX_SIZE+1) = 최신 MAX_SIZE 개를 뺀 나머지
        redisTemplate.opsForZSet().removeRange(key, 0, -(MAX_SIZE + 1));
        redisTemplate.expire(key, TTL);
    }

    /** 최신순. */
    public List<TypedTuple<String>> findAll(Long userId) {
        Set<TypedTuple<String>> tuples = redisTemplate.opsForZSet().reverseRangeWithScores(key(userId), 0, MAX_SIZE - 1);
        return tuples == null ? List.of() : tuples.stream().filter(Objects::nonNull).toList();
    }

    public void remove(Long userId, String keyword) {
        redisTemplate.opsForZSet().remove(key(userId), keyword);
    }

    public void removeAll(Long userId) {
        redisTemplate.delete(key(userId));
    }

    private String key(Long userId) {
        return KEY_PREFIX + userId;
    }
}
