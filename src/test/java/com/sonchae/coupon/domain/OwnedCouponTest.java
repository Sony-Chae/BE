package com.sonchae.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class OwnedCouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 12, 0);

    @Test
    void 합계가_최소_금액_이상이면_정해진_금액을_깎는다() {
        OwnedCoupon coupon = coupon(1L, false, NOW.plusDays(1));
        assertThat(coupon.discountFor(9_999)).isZero();
        assertThat(coupon.discountFor(10_000)).isEqualTo(3_000);
        assertThat(coupon.discountFor(1_000_000)).isEqualTo(3_000);
    }

    @Test
    void 카테고리_쿠폰은_그_대분류만_전체_쿠폰은_모든_상품이_대상() {
        assertThat(coupon(1L, false, NOW.plusDays(1)).appliesTo(1L)).isTrue();
        assertThat(coupon(1L, false, NOW.plusDays(1)).appliesTo(2L)).isFalse();
        assertThat(coupon(null, false, NOW.plusDays(1)).appliesTo(2L)).isTrue();
    }

    @Test
    void 쓸_수_없는_사유마다_다른_에러() {
        assertThatCode(() -> coupon(1L, false, NOW.plusDays(1)).validateUsable(10_000, NOW)).doesNotThrowAnyException();
        assertError(CouponErrorCode._COUPON_ALREADY_USED, coupon(1L, true, NOW.plusDays(1)), 10_000);
        assertError(CouponErrorCode._COUPON_USAGE_EXPIRED, coupon(1L, false, NOW), 10_000);
        assertError(CouponErrorCode._COUPON_MIN_AMOUNT_NOT_MET, coupon(1L, false, NOW.plusDays(1)), 9_999);
    }

    private static void assertError(CouponErrorCode expected, OwnedCoupon coupon, int targetAmount) {
        assertThatThrownBy(() -> coupon.validateUsable(targetAmount, NOW))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode()).isEqualTo(expected);
    }

    private static OwnedCoupon coupon(Long categoryId, boolean used, LocalDateTime expiresAt) {
        return new OwnedCoupon(1L, 1L, "쿠폰", categoryId, 3_000, 10_000, expiresAt, used);
    }
}
