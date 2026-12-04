package com.sonchae.search.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecentSearchServiceTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "소시지|소시지",
            "'  소시지  '|소시지",
            "'소시지   빵'|소시지 빵",
            "'\t소시지\n빵 '|소시지 빵",
    })
    void 검색어는_앞뒤_공백을_지우고_연속_공백을_하나로_합친다(String input, String expected) {
        assertThat(RecentSearchService.normalize(input)).isEqualTo(expected);
    }
}
