package com.sonchae.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 11, 0);
    private static final LocalDateTime OPENS_AT = LocalDateTime.of(2026, 12, 7, 12, 0);
    private static final LocalDateTime EXPIRES_AT = LocalDateTime.of(2026, 12, 14, 0, 0);

    private static Coupon fixed(int totalQuantity) {
        return Coupon.create("선착순", totalQuantity, OPENS_AT, EXPIRES_AT,
                DiscountType.FIXED, BigDecimal.valueOf(3000), null, null, NOW);
    }

    @Nested
    class 상태 {

        @Test
        void 오픈_전이면_SCHEDULED() {
            assertThat(fixed(100).status(OPENS_AT.minusNanos(1))).isEqualTo(CouponStatus.SCHEDULED);
        }

        @Test
        void 오픈_시각_정각부터_OPEN() {
            assertThat(fixed(100).status(OPENS_AT)).isEqualTo(CouponStatus.OPEN);
        }

        @Test
        void 만료_시각_정각부터_EXPIRED() {
            Coupon coupon = fixed(100);
            assertThat(coupon.status(EXPIRES_AT.minusNanos(1))).isEqualTo(CouponStatus.OPEN);
            assertThat(coupon.status(EXPIRES_AT)).isEqualTo(CouponStatus.EXPIRED);
        }

        @Test
        void 새로_만든_쿠폰은_발급_0장이라_남은_수량이_전체() {
            Coupon coupon = fixed(100);
            assertThat(coupon.getIssuedQuantity()).isZero();
            assertThat(coupon.remainingQuantity()).isEqualTo(100);
            assertThat(coupon.isSoldOut()).isFalse();
        }
    }

    @Nested
    class 기간_검증 {

        @Test
        void 오픈_시각이_과거여도_만들_수_있다() {
            Coupon coupon = Coupon.create("즉시 오픈", 10, NOW.minusHours(1), EXPIRES_AT,
                    DiscountType.FIXED, BigDecimal.valueOf(1000), null, null, NOW);
            assertThat(coupon.status(NOW)).isEqualTo(CouponStatus.OPEN);
        }

        @Test
        void 오픈_시각이_만료_시각과_같거나_뒤면_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_PERIOD, () -> Coupon.create("x", 10, EXPIRES_AT, EXPIRES_AT,
                    DiscountType.FIXED, BigDecimal.valueOf(1000), null, null, NOW));
        }

        @Test
        void 이미_만료된_쿠폰은_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_PERIOD, () -> Coupon.create("x", 10,
                    NOW.minusDays(2), NOW.minusDays(1), DiscountType.FIXED, BigDecimal.valueOf(1000), null, null, NOW));
        }
    }

    @Nested
    class 할인_규칙_검증 {

        @ParameterizedTest(name = "정률 {0}% → 허용")
        @CsvSource({"0.5", "10", "12.25", "100"})
        void 정률은_100_이하(String value) {
            Coupon coupon = Coupon.create("x", 10, OPENS_AT, EXPIRES_AT,
                    DiscountType.PERCENTAGE, new BigDecimal(value), null, 5000L, NOW);
            assertThat(coupon.getMaxDiscountAmount()).isEqualTo(5000L);
        }

        @Test
        void 정률이_100_초과면_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_DISCOUNT, () -> Coupon.create("x", 10, OPENS_AT, EXPIRES_AT,
                    DiscountType.PERCENTAGE, new BigDecimal("100.01"), null, null, NOW));
        }

        @Test
        void 정액은_소수점_0_은_정수로_본다() {
            Coupon coupon = Coupon.create("x", 10, OPENS_AT, EXPIRES_AT,
                    DiscountType.FIXED, new BigDecimal("3000.00"), null, null, NOW);
            assertThat(coupon.getDiscountValue()).isEqualByComparingTo("3000");
        }

        @Test
        void 정액이_정수가_아니면_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_DISCOUNT, () -> Coupon.create("x", 10, OPENS_AT, EXPIRES_AT,
                    DiscountType.FIXED, new BigDecimal("3000.5"), null, null, NOW));
        }

        @Test
        void 정액에_최대_할인_금액을_두면_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_DISCOUNT, () -> Coupon.create("x", 10, OPENS_AT, EXPIRES_AT,
                    DiscountType.FIXED, BigDecimal.valueOf(3000), null, 5000L, NOW));
        }
    }

    private static void assertInvalid(CouponErrorCode expected, Runnable create) {
        assertThatThrownBy(create::run)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getErrorReasonHttpStatus().code())
                .isEqualTo(expected.getCode());
    }
}
