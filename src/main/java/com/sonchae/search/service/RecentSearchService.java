package com.sonchae.search.service;

import com.sonchae.search.controller.dto.response.RecentSearchResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecentSearchService {

    private final RecentSearchStore recentSearchStore;

    /**
     * 상품 검색 시 호출된다 (로그인 회원, 첫 페이지, 결과 1건 이상일 때만). 저장 실패(Redis 장애 등)가 상품 검색까지 실패시키지 않도록 예외를 삼키고 로그만 남긴다.
     */
    public void record(Long userId, String keyword) {
        String normalized = KeywordNormalizer.normalize(keyword);
        if (normalized.isEmpty()) {
            return;
        }
        try {
            recentSearchStore.add(userId, normalized, System.currentTimeMillis());
        } catch (RuntimeException e) {
            log.warn("최근 검색어 저장 실패 userId={}", userId, e);
        }
    }

    public List<RecentSearchResponse> getRecentSearches(Long userId) {
        return recentSearchStore.findAll(userId).stream()
                .map(RecentSearchResponse::from)
                .toList();
    }

    /** 없는 검색어를 지워도 204 (삭제 결과는 "없다" 로 같다). */
    public void delete(Long userId, String keyword) {
        recentSearchStore.remove(userId, KeywordNormalizer.normalize(keyword));
    }

    public void deleteAll(Long userId) {
        recentSearchStore.removeAll(userId);
    }
}
