package com.sonchae.product.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.sonchae.product.controller.dto.response.BestSellerResponse;
import com.sonchae.product.controller.dto.response.BestSellersResponse;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.BestSellerRow;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class BestSellerServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 22, 50);

    private final ProductMapper productMapper = mock(ProductMapper.class);
    private final BestSellerService service =
            new BestSellerService(productMapper, Clock.fixed(NOW.atZone(KST).toInstant(), KST));

    @Test
    void 계산_전에는_빈_순위와_null_시각() {
        assertThat(service.getBestSellers().products()).isEmpty();
        assertThat(service.getBestSellers().updatedAt()).isNull();
    }

    @Test
    void 최근_3일을_집계해_순위를_매기고_조회는_DB_를_부르지_않는다() {
        given(productMapper.findBestSellers(NOW.minusDays(3), 10)).willReturn(List.of(row(7L, 30L), row(3L, 20L)));

        service.refresh();
        service.getBestSellers();
        BestSellersResponse response = service.getBestSellers();

        assertThat(response.updatedAt()).isEqualTo(NOW);
        assertThat(response.products()).extracting(BestSellerResponse::rank).containsExactly(1, 2);
        assertThat(response.products()).extracting(b -> b.product().id()).containsExactly(7L, 3L);
        assertThat(response.products()).extracting(BestSellerResponse::soldCount).containsExactly(30L, 20L);
        verify(productMapper, times(1)).findBestSellers(any(), anyInt());
    }

    @Test
    void 계산에_실패하면_직전_순위를_유지한다() {
        given(productMapper.findBestSellers(any(), anyInt()))
                .willReturn(List.of(row(7L, 30L))).willThrow(new IllegalStateException("DB"));
        service.refresh();

        assertThatThrownBy(service::refresh).isInstanceOf(IllegalStateException.class);
        assertThat(service.getBestSellers().products()).hasSize(1);
    }

    private static BestSellerRow row(Long id, Long soldCount) {
        BestSellerRow row = new BestSellerRow();
        ReflectionTestUtils.setField(row, "id", id);
        ReflectionTestUtils.setField(row, "price", 1000);
        ReflectionTestUtils.setField(row, "stockQuantity", 5);
        ReflectionTestUtils.setField(row, "soldCount", soldCount);
        return row;
    }
}
