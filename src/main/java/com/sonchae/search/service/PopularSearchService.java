package com.sonchae.search.service;

import com.sonchae.search.controller.dto.response.PopularSearchesResponse;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 인기 검색어. 1시간 단위로 검색 수를 세고, 최근 24시간(현재 시간대 포함 24개 키)을 합쳐 상위 10개를 보여준다.
 * 한꺼번에 비워지지 않고 한 시간이 지날 때마다 가장 오래된 1시간이 빠지는 슬라이딩 방식이다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PopularSearchService {

    static final int TOP_N = 10;
    static final int WINDOW_HOURS = 24;
    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter HOUR_BUCKET = DateTimeFormatter.ofPattern("yyyyMMddHH");

    private final PopularSearchStore popularSearchStore;

    /**
     * 상품 검색 시 호출된다 (로그인 회원, 첫 페이지, 결과 1건 이상일 때만).
     * 같은 회원의 같은 검색어는 1시간에 1번만 센다 (도배로 순위 조작 방지).
     * 저장 실패가 상품 검색을 실패시키지 않도록 예외는 로그만 남긴다.
     */
    public void record(Long userId, String keyword) {
        String normalized = KeywordNormalizer.normalize(keyword);
        if (normalized.isEmpty()) {
            return;
        }
        try {
            popularSearchStore.incrementOncePerHour(userId, normalized, hourBucket(LocalDateTime.now(KST)));
        } catch (RuntimeException e) {
            log.warn("인기 검색어 집계 실패 userId={}", userId, e);
        }
    }

    /** 최근 24시간 집계로 순위를 다시 계산한다 (스케줄러가 5분마다 호출). */
    public void refreshRanking() {
        LocalDateTime now = LocalDateTime.now(KST);
        popularSearchStore.rebuildRanking(hourBuckets(now), TOP_N, System.currentTimeMillis());
    }

    /** 조회는 미리 계산해 둔 결과만 읽는다. */
    public PopularSearchesResponse getPopularSearches() {
        return PopularSearchesResponse.of(popularSearchStore.findRanking(TOP_N), popularSearchStore.findUpdatedAt());
    }

    /** 현재 시간대부터 23시간 전까지 24개 (최신순). */
    static List<String> hourBuckets(LocalDateTime now) {
        return IntStream.range(0, WINDOW_HOURS)
                .mapToObj(i -> hourBucket(now.minusHours(i)))
                .toList();
    }

    static String hourBucket(LocalDateTime time) {
        return time.format(HOUR_BUCKET);
    }
}
