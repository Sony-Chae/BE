package com.sonchae.coupon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.controller.dto.response.TodayCouponResponse;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CouponServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final LocalDateTime NOW = TODAY.atTime(15, 0);
    private static final Long USER_ID = 7L;

    private final CouponMapper couponMapper = mock(CouponMapper.class);
    private final CategoryMapper categoryMapper = mock(CategoryMapper.class);
    private final CouponService service =
            new CouponService(couponMapper, categoryMapper, Clock.fixed(NOW.atZone(KST).toInstant(), KST));

    @BeforeEach
    void setUp() {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(1L);
        when(category.getName()).thenReturn("과자·간식");
        when(categoryMapper.findAll()).thenReturn(List.of(category));
        // mock 은 조회 범위가 오늘 00시 ~ 내일 00시일 때만 회차를 돌려준다
        List<Coupon> coupons = List.of(coupon(10L, 12, 14), coupon(11L, 14, 16), coupon(12L, 16, 20));
        when(couponMapper.findDailyCoupons(TODAY.atStartOfDay(), TODAY.plusDays(1).atStartOfDay())).thenReturn(coupons);
    }

    @Test
    void 마감된_회차까지_상태와_남은_초를_담는다() {
        List<TodayCouponResponse> coupons = service.getTodayCoupons(null).coupons();

        assertThat(coupons).extracting(TodayCouponResponse::status)
                .containsExactly(CouponStatus.CLOSED, CouponStatus.OPEN, CouponStatus.SCHEDULED);
        assertThat(coupons).extracting(TodayCouponResponse::secondsUntilOpen).containsExactly(0L, 0L, 3600L);
        assertThat(coupons).extracting(TodayCouponResponse::secondsUntilClose).containsExactly(0L, 3600L, 18000L);
        assertThat(coupons).extracting(TodayCouponResponse::categoryName).containsOnly("과자·간식");
    }

    @Test
    void 로그인하면_받은_회차만_issued_true() {
        when(couponMapper.findIssuedCouponIds(USER_ID, List.of(10L, 11L, 12L))).thenReturn(List.of(11L));

        assertThat(service.getTodayCoupons(USER_ID).coupons()).extracting(TodayCouponResponse::issued)
                .containsExactly(false, true, false);
    }

    @Test
    void 로그인하지_않으면_issued_는_null_이고_이력을_조회하지_않는다() {
        assertThat(service.getTodayCoupons(null).coupons()).extracting(TodayCouponResponse::issued).containsOnlyNulls();
        verify(couponMapper, never()).findIssuedCouponIds(any(), any());
    }

    @Test
    void 오늘_회차가_없으면_빈_목록() {
        when(couponMapper.findDailyCoupons(any(), any())).thenReturn(List.of());

        assertThat(service.getTodayCoupons(USER_ID).coupons()).isEmpty();
        verify(couponMapper, never()).findIssuedCouponIds(any(), any());
    }

    private static Coupon coupon(Long id, int openHour, int closeHour) {
        Coupon coupon = Coupon.createDaily(openHour + "시", 1L, 100,
                TODAY.atTime(openHour, 0), TODAY.atTime(closeHour, 0), TODAY.atStartOfDay());
        ReflectionTestUtils.setField(coupon, "id", id);
        return coupon;
    }
}
