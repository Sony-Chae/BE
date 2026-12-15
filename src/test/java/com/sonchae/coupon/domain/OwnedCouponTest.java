package com.sonchae.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OwnedCouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);

    @Test
    void 정률_할인은_원_미만을_버린다() {
        assertThat(coupon(1L, 15, 5_000L, false, NOW.plusDays(1)).discountFor(3_333)).isEqualTo(499); // 499.95
    }

    @Test
    void 최대_할인_금액을_넘지_않는다() {
        OwnedCoupon daily = coupon(1L, 15, 5_000L, false, NOW.plusDays(1));
        assertThat(daily.discountFor(33_340)).isEqualTo(5_000);
        assertThat(daily.discountFor(1_000_000)).isEqualTo(5_000);
    }

    @Test
    void 특별_쿠폰은_상한이_없고_모든_상품에_쓴다() {
        OwnedCoupon special = coupon(null, 30, null, false, NOW.plusDays(1));
        assertThat(special.discountFor(100_000)).isEqualTo(30_000);
        assertThat(special.appliesTo(1L)).isTrue();
        assertThat(special.appliesTo(null)).isTrue();
    }

    @Test
    void 정액_할인은_상품_금액을_넘지_않는다() {
        OwnedCoupon fixed = new OwnedCoupon(1L, 1L, "정액", null, DiscountType.FIXED, new BigDecimal("3000.00"),
                null, NOW.plusDays(1), false);
        assertThat(fixed.discountFor(2_000)).isEqualTo(2_000);
        assertThat(fixed.discountFor(10_000)).isEqualTo(3_000);
    }

    @Test
    void 쓸_수_없는_사유마다_다른_에러() {
        assertError(CouponErrorCode._COUPON_ALREADY_USED, coupon(1L, 15, 5_000L, true, NOW.plusDays(1)), 1L);
        assertError(CouponErrorCode._COUPON_USAGE_EXPIRED, coupon(1L, 15, 5_000L, false, NOW), 1L);
        assertError(CouponErrorCode._COUPON_NOT_APPLICABLE, coupon(1L, 15, 5_000L, false, NOW.plusDays(1)), 2L);
    }

    private static void assertError(CouponErrorCode expected, OwnedCoupon coupon, Long topCategoryId) {
        assertThatThrownBy(() -> coupon.validateApplicable(topCategoryId, NOW))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(expected);
    }

    private static OwnedCoupon coupon(Long categoryId, int rate, Long max, boolean used, LocalDateTime expiresAt) {
        return new OwnedCoupon(1L, 1L, "쿠폰", categoryId, DiscountType.PERCENTAGE,
                BigDecimal.valueOf(rate), max, expiresAt, used);
    }
}
