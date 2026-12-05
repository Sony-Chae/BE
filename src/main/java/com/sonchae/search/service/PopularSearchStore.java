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
 * 인기 검색어 Redis 저장소.
 * <pre>
 * search:popular:count:{yyyyMMddHH}       ZSET  검색어 → 그 1시간 동안 검색한 회원 수. 25시간 뒤 만료
 * search:popular:dedup:{userId}:{검색어}    STRING 같은 회원의 같은 검색어를 1시간에 1번만 세기 위한 표시. 1시간 뒤 만료
 * search:popular:ranking                  ZSET  최근 24개 시간 키를 합친 결과 (상위 N개만 남김). 스케줄러가 갱신
 * search:popular:updated-at               STRING ranking 을 마지막으로 계산한 시각 (epoch ms)
 * </pre>
 */
@Component
@RequiredArgsConstructor
public class PopularSearchStore {

    private static final String COUNT_PREFIX = "search:popular:count:";
    private static final String DEDUP_PREFIX = "search:popular:dedup:";
    private static final String RANKING_KEY = "search:popular:ranking";
    private static final String UPDATED_AT_KEY = "search:popular:updated-at";

    /** 24시간 창 + 마지막 갱신 여유 1시간 */
    private static final Duration COUNT_TTL = Duration.ofHours(25);
    private static final Duration DEDUP_TTL = Duration.ofHours(1);

    private final StringRedisTemplate redisTemplate;

    /**
     * 이 회원이 최근 1시간 안에 같은 검색어로 센 적이 없을 때만 +1 한다.
     * @return 셌으면 true
     */
    public boolean incrementOncePerHour(Long userId, String keyword, String hourBucket) {
        Boolean first = redisTemplate.opsForValue()
                .setIfAbsent(DEDUP_PREFIX + userId + ":" + keyword, "1", DEDUP_TTL);
        if (!Boolean.TRUE.equals(first)) {
            return false;
        }
        String countKey = COUNT_PREFIX + hourBucket;
        redisTemplate.opsForZSet().incrementScore(countKey, keyword, 1);
        redisTemplate.expire(countKey, COUNT_TTL);
        return true;
    }

    /**
     * 시간 키들을 합쳐 ranking 을 다시 만든다. ZUNIONSTORE 가 ranking 을 통째로 덮어쓰므로 이전 결과는 남지 않는다.
     * 합친 뒤 상위 topN 개만 남긴다 (자르기 전 잠깐 읽혀도 상위 N 개는 같다).
     */
    public void rebuildRanking(List<String> hourBuckets, int topN, long updatedAtMillis) {
        List<String> keys = hourBuckets.stream().map(b -> COUNT_PREFIX + b).toList();
        redisTemplate.opsForZSet().unionAndStore(keys.getFirst(), keys.subList(1, keys.size()), RANKING_KEY);
        redisTemplate.opsForZSet().removeRange(RANKING_KEY, 0, -(topN + 1));
        redisTemplate.opsForValue().set(UPDATED_AT_KEY, String.valueOf(updatedAtMillis));
    }

    /** 검색 수 내림차순 (같으면 Redis 기본 순서: 검색어 역사전순). */
    public List<TypedTuple<String>> findRanking(int topN) {
        Set<TypedTuple<String>> tuples = redisTemplate.opsForZSet().reverseRangeWithScores(RANKING_KEY, 0, topN - 1);
        return tuples == null ? List.of() : tuples.stream().filter(Objects::nonNull).toList();
    }

    /** @return 아직 한 번도 계산하지 않았으면 null */
    public Long findUpdatedAt() {
        String value = redisTemplate.opsForValue().get(UPDATED_AT_KEY);
        return value == null ? null : Long.valueOf(value);
    }
}
