package com.sonchae.coupon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.domain.CouponHistory;
import com.sonchae.coupon.kafka.CouponIssueMessage;
import com.sonchae.coupon.mapper.CouponMapper;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class CouponIssueBatchServiceTest {

    private static final Long COUPON_ID = 1L;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 12, 12, 0);

    private final CouponMapper couponMapper = mock(CouponMapper.class);
    private final CouponIssueBatchService service = new CouponIssueBatchService(couponMapper);

    @Test
    void 여러_명을_한_번에_저장하고_실제로_들어간_수만큼_수량을_올린다() {
        givenRemaining(10);
        given(couponMapper.insertHistoriesIgnoringDuplicates(anyList())).willReturn(2); // 1명은 이미 받은 회원

        int saved = service.save(COUPON_ID, List.of(message(1L), message(2L), message(3L)));

        assertThat(saved).isEqualTo(2);
        assertThat(insertedUserIds()).containsExactly(1L, 2L, 3L);
        verify(couponMapper).increaseIssuedQuantity(COUPON_ID, 2);
    }

    @Test
    void 한_배치에_같은_회원이_두_번_있으면_먼저_온_것만_저장한다() {
        givenRemaining(10);
        given(couponMapper.insertHistoriesIgnoringDuplicates(anyList())).willReturn(2);

        service.save(COUPON_ID, List.of(message(1L), message(2L), message(1L)));

        assertThat(insertedUserIds()).containsExactly(1L, 2L);
    }

    @Test
    void 남은_수량보다_많으면_먼저_온_순서로_남은_수량까지만_저장한다() {
        givenRemaining(2);
        given(couponMapper.insertHistoriesIgnoringDuplicates(anyList())).willReturn(2);

        service.save(COUPON_ID, List.of(message(1L), message(2L), message(3L)));

        assertThat(insertedUserIds()).containsExactly(1L, 2L);
        verify(couponMapper).increaseIssuedQuantity(COUPON_ID, 2);
    }

    @Test
    void 매진이면_아무것도_저장하지_않는다() {
        givenRemaining(0);

        assertThat(service.save(COUPON_ID, List.of(message(1L)))).isZero();

        verify(couponMapper, never()).insertHistoriesIgnoringDuplicates(anyList());
        verify(couponMapper, never()).increaseIssuedQuantity(any(), anyInt());
    }

    @Test
    void 전부_이미_받은_회원이면_수량을_올리지_않는다() {
        givenRemaining(10);
        given(couponMapper.insertHistoriesIgnoringDuplicates(anyList())).willReturn(0);

        assertThat(service.save(COUPON_ID, List.of(message(1L)))).isZero();

        verify(couponMapper, never()).increaseIssuedQuantity(eq(COUPON_ID), anyInt());
    }

    @Test
    void 없는_쿠폰이면_건너뛴다() {
        given(couponMapper.findByIdForUpdate(COUPON_ID)).willReturn(Optional.empty());

        assertThat(service.save(COUPON_ID, List.of(message(1L)))).isZero();

        verify(couponMapper, never()).insertHistoriesIgnoringDuplicates(anyList());
    }

    private void givenRemaining(int remaining) {
        Coupon coupon = mock(Coupon.class);
        given(coupon.remainingQuantity()).willReturn(remaining);
        given(couponMapper.findByIdForUpdate(COUPON_ID)).willReturn(Optional.of(coupon));
    }

    private static CouponIssueMessage message(Long userId) {
        return CouponIssueMessage.of(COUPON_ID, userId, NOW);
    }

    @SuppressWarnings("unchecked")
    private List<Long> insertedUserIds() {
        ArgumentCaptor<List<CouponHistory>> captor = ArgumentCaptor.forClass(List.class);
        verify(couponMapper).insertHistoriesIgnoringDuplicates(captor.capture());
        return captor.getValue().stream().map(CouponHistory::getUserId).toList();
    }
}
