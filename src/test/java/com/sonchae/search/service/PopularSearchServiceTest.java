package com.sonchae.search.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class PopularSearchServiceTest {

    @Test
    void 현재_시간대부터_23시간_전까지_24개_시간_키를_만든다() {
        List<String> buckets = PopularSearchService.hourBuckets(LocalDateTime.of(2026, 12, 5, 14, 59, 59));

        assertThat(buckets).hasSize(24);
        assertThat(buckets.getFirst()).isEqualTo("2026120514");
        assertThat(buckets.getLast()).isEqualTo("2026120415");
        assertThat(buckets).doesNotHaveDuplicates();
    }

    @Test
    void 자정과_월말을_넘어가도_시간_키가_이어진다() {
        List<String> buckets = PopularSearchService.hourBuckets(LocalDateTime.of(2027, 1, 1, 0, 10));

        assertThat(buckets.subList(0, 3)).containsExactly("2027010100", "2026123123", "2026123122");
        assertThat(buckets.getLast()).isEqualTo("2026123101");
    }
}
