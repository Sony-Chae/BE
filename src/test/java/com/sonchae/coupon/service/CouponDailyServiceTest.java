package com.sonchae.coupon.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import com.sonchae.coupon.domain.Coupon;
import com.sonchae.coupon.mapper.CouponMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

class CouponDailyServiceTest {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 15);
    private static final CouponDailyProperties PROPERTIES =
            new CouponDailyProperties(true, List.of(12, 14, 16, 20), 100, List.of(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L));

    private final CouponMapper couponMapper = mock(CouponMapper.class);
    private final CategoryMapper categoryMapper = mock(CategoryMapper.class);

    @BeforeEach
    void setUp() {
        when(categoryMapper.findById(anyLong())).thenAnswer(inv -> Optional.of(topCategory(inv.getArgument(0))));
    }

    @Test
    void 자정에_돌리면_4회차를_만들고_각_회차는_다음_회차_오픈에_마감된다() {
        int created = service(TODAY.atStartOfDay()).createTodayCoupons();

        assertThat(created).isEqualTo(4);
        List<Coupon> coupons = insertedCoupons(4);
        assertThat(coupons).extracting(Coupon::getOpensAt).containsExactly(
                TODAY.atTime(12, 0), TODAY.atTime(14, 0), TODAY.atTime(16, 0), TODAY.atTime(20, 0));
        assertThat(coupons).extracting(Coupon::getClosesAt).containsExactly(
                TODAY.atTime(14, 0), TODAY.atTime(16, 0), TODAY.atTime(20, 0), TODAY.plusDays(1).atStartOfDay());
    }

    @Test
    void 회차_쿠폰은_카테고리_전용_15퍼센트_최대_5천원_100장() {
        service(TODAY.atStartOfDay()).createTodayCoupons();

        Coupon coupon = insertedCoupons(4).getFirst();
        assertThat(coupon.getCategoryId()).isNotNull();
        assertThat(coupon.getDiscountValue()).isEqualByComparingTo("15");
        assertThat(coupon.getMaxDiscountAmount()).isEqualTo(5_000L);
        assertThat(coupon.getTotalQuantity()).isEqualTo(100);
        assertThat(coupon.getName()).isEqualTo("12시 카테고리" + coupon.getCategoryId() + " 할인 쿠폰");
    }

    @Test
    void 오후에_서버를_켜면_이미_마감된_회차는_건너뛴다() {
        // 15시: 12시 회차(14시 마감)는 끝났고, 14시 회차(16시 마감)는 진행 중
        int created = service(TODAY.atTime(15, 0)).createTodayCoupons();

        assertThat(created).isEqualTo(3);
        assertThat(insertedCoupons(3)).extracting(Coupon::getOpensAt).containsExactly(
                TODAY.atTime(14, 0), TODAY.atTime(16, 0), TODAY.atTime(20, 0));
    }

    @Test
    void 이미_있는_회차는_건너뛰고_나머지만_만든다() {
        doThrow(new DuplicateKeyException("uk_coupon_opens_category"))
                .doNothing()
                .when(couponMapper).insert(any());

        int created = service(TODAY.atStartOfDay()).createTodayCoupons();

        assertThat(created).isEqualTo(3);
        verify(couponMapper, times(4)).insert(any());
    }

    @Test
    void 카테고리는_하루_안에서_겹치지_않고_날마다_이어서_돌아간다() {
        CouponDailyService service = service(TODAY.atStartOfDay());

        List<Long> today = IntStream.range(0, 4).mapToObj(slot -> service.categoryIdFor(TODAY, slot)).toList();
        List<Long> tomorrow = IntStream.range(0, 4).mapToObj(slot -> service.categoryIdFor(TODAY.plusDays(1), slot)).toList();

        assertThat(new HashSet<>(today)).hasSize(4);
        assertThat(tomorrow.getFirst()).isEqualTo(next(today.getLast()));
        assertThat(service.categoryIdFor(TODAY, 0)).isEqualTo(service.categoryIdFor(TODAY, 0)); // 다시 돌려도 같은 값
    }

    @Test
    void 열흘이면_10개_카테고리가_모두_나온다() {
        CouponDailyService service = service(TODAY.atStartOfDay());
        Set<Long> seen = new HashSet<>();
        for (int day = 0; day < 10; day++)
            for (int slot = 0; slot < 4; slot++)
                seen.add(service.categoryIdFor(TODAY.plusDays(day), slot));

        assertThat(seen).containsExactlyInAnyOrderElementsOf(PROPERTIES.categoryIds());
    }

    @Test
    void 대분류가_아니면_만들지_않는다() {
        Category sub = mock(Category.class);
        when(sub.getDepth()).thenReturn(2);
        when(categoryMapper.findById(anyLong())).thenReturn(Optional.of(sub));

        assertThatThrownBy(() -> service(TODAY.atStartOfDay()).createTodayCoupons())
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 설정_오픈_시각이_오름차순이_아니면_기동_실패() {
        assertThatThrownBy(() -> new CouponDailyProperties(true, List.of(14, 12), 100, List.of(1L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private CouponDailyService service(LocalDateTime now) {
        Clock clock = Clock.fixed(now.atZone(KST).toInstant(), KST);
        return new CouponDailyService(couponMapper, categoryMapper, PROPERTIES, clock);
    }

    private List<Coupon> insertedCoupons(int count) {
        ArgumentCaptor<Coupon> captor = ArgumentCaptor.forClass(Coupon.class);
        verify(couponMapper, times(count)).insert(captor.capture());
        return captor.getAllValues();
    }

    private static Long next(Long categoryId) {
        List<Long> ids = PROPERTIES.categoryIds();
        return ids.get((ids.indexOf(categoryId) + 1) % ids.size());
    }

    private static Category topCategory(Long id) {
        Category category = mock(Category.class);
        when(category.getId()).thenReturn(id);
        when(category.getName()).thenReturn("카테고리" + id);
        when(category.getDepth()).thenReturn(1);
        return category;
    }
}
