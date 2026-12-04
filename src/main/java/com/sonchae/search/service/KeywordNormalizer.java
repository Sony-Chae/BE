package com.sonchae.search.service;

/** 검색어 정규화. 최근 검색어·인기 검색어가 같은 규칙으로 같은 검색어를 판단하도록 한 곳에 둔다. */
public final class KeywordNormalizer {

    private KeywordNormalizer() {
    }

    /** 앞뒤 공백 제거 + 연속 공백을 하나로. "소시지  빵" 과 " 소시지 빵" 을 같은 검색어로 본다. */
    public static String normalize(String keyword) {
        return keyword.strip().replaceAll("\\s+", " ");
    }
}
