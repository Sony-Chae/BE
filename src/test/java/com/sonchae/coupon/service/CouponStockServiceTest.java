package com.sonchae.coupon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CouponStockServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final Long COUPON_ID = 26L;
    private static final LocalDateTime OPENS_AT = LocalDateTime.of(2026, 12, 15, 12, 0);
    private static final LocalDateTime CLOSES_AT = LocalDateTime.of(2026, 12, 15, 14, 0);

    private final CouponMapper couponMapper = mock(CouponMapper.class);
    private final Clock clock = mock(Clock.class);
    private final CouponStockService service = new CouponStockService(couponMapper, clock);

    @BeforeEach
    void setUp() {
        when(clock.getZone()).thenReturn(KST);
        setNow(OPENS_AT.plusHours(1));
    }

    @Test
    void 일초_안에는_캐시를_쓰고_일초가_되면_다시_조회한다() {
        LocalDateTime start = OPENS_AT.plusHours(1);
        Coupon first = coupon(10);
        Coupon second = coupon(60);
        when(couponMapper.findById(COUPON_ID)).thenReturn(Optional.of(first), Optional.of(second));

        assertThat(service.getStock(COUPON_ID).remainingQuantity()).isEqualTo(90);
        setNow(start.plusNanos(999_000_000));
        assertThat(service.getStock(COUPON_ID).remainingQuantity()).isEqualTo(90);
        verify(couponMapper, times(1)).findById(COUPON_ID);

        setNow(start.plusSeconds(1));
        assertThat(service.getStock(COUPON_ID).remainingQuantity()).isEqualTo(40);
        verify(couponMapper, times(2)).findById(COUPON_ID);
    }

    @Test
    void 캐시된_동안에도_마감은_제시각에_보인다() {
        Coupon coupon = coupon(10);
        when(couponMapper.findById(COUPON_ID)).thenReturn(Optional.of(coupon));

        setNow(CLOSES_AT.minusNanos(500_000_000));
        assertThat(service.getStock(COUPON_ID).status()).isEqualTo(CouponStatus.OPEN);
        setNow(CLOSES_AT);
        assertThat(service.getStock(COUPON_ID).status()).isEqualTo(CouponStatus.CLOSED);
        verify(couponMapper, times(1)).findById(COUPON_ID);
    }

    @Test
    void 동시에_몰려도_DB_조회는_한_번() throws Exception {
        Coupon coupon = coupon(10);
        when(couponMapper.findById(COUPON_ID)).thenAnswer(inv -> {
            Thread.sleep(50); // 조회하는 동안 나머지 요청이 도착하게
            return Optional.of(coupon);
        });
        int threads = 30;
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            Callable<Integer> poll = () -> {
                start.await();
                return service.getStock(COUPON_ID).remainingQuantity();
            };
            List<Future<Integer>> results = IntStream.range(0, threads).mapToObj(i -> pool.submit(poll)).toList();
            start.countDown();
            for (Future<Integer> result : results) assertThat(result.get()).isEqualTo(90);
        }
        verify(couponMapper, times(1)).findById(COUPON_ID);
    }

    @Test
    void 없는_쿠폰은_404_이고_캐시하지_않는다() {
        when(couponMapper.findById(COUPON_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getStock(COUPON_ID)).isInstanceOf(GeneralException.class);
        assertThatThrownBy(() -> service.getStock(COUPON_ID)).isInstanceOf(GeneralException.class);
        verify(couponMapper, times(2)).findById(COUPON_ID);
    }

    private void setNow(LocalDateTime now) {
        when(clock.instant()).thenReturn(now.atZone(KST).toInstant());
    }

    private static Coupon coupon(int issued) {
        Coupon coupon = Coupon.createDaily("12시", 1L, 100, OPENS_AT, CLOSES_AT, OPENS_AT);
        ReflectionTestUtils.setField(coupon, "id", COUPON_ID);
        ReflectionTestUtils.setField(coupon, "issuedQuantity", issued);
        return coupon;
    }
}
