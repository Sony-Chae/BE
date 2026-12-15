package com.sonchae.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.coupon.constants.CouponStatus;
import com.sonchae.coupon.constants.DiscountType;
import com.sonchae.global.payload.code.error.CouponErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class CouponTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 7, 11, 0);
    private static final LocalDateTime OPENS_AT = LocalDateTime.of(2026, 12, 7, 12, 0);
    private static final LocalDateTime CLOSES_AT = LocalDateTime.of(2026, 12, 7, 14, 0);

    private static Coupon coupon(int totalQuantity) {
        return Coupon.create("선착순", totalQuantity, OPENS_AT, CLOSES_AT, NOW);
    }

    @Nested
    class 상태 {

        @Test
        void 오픈_전이면_SCHEDULED() {
            assertThat(coupon(100).status(OPENS_AT.minusNanos(1))).isEqualTo(CouponStatus.SCHEDULED);
        }

        @Test
        void 오픈_시각_정각부터_OPEN() {
            assertThat(coupon(100).status(OPENS_AT)).isEqualTo(CouponStatus.OPEN);
        }

        @Test
        void 마감_시각_정각부터_CLOSED() {
            Coupon coupon = coupon(100);
            assertThat(coupon.status(CLOSES_AT.minusNanos(1))).isEqualTo(CouponStatus.OPEN);
            assertThat(coupon.status(CLOSES_AT)).isEqualTo(CouponStatus.CLOSED);
        }

        @Test
        void 새로_만든_쿠폰은_발급_0장이라_남은_수량이_전체() {
            Coupon coupon = coupon(100);
            assertThat(coupon.getIssuedQuantity()).isZero();
            assertThat(coupon.remainingQuantity()).isEqualTo(100);
            assertThat(coupon.isSoldOut()).isFalse();
        }
    }

    @Nested
    class 기간_검증 {

        @Test
        void 오픈_시각이_과거여도_만들_수_있다() {
            Coupon coupon = Coupon.create("즉시 오픈", 10, NOW.minusHours(1), CLOSES_AT, NOW);
            assertThat(coupon.status(NOW)).isEqualTo(CouponStatus.OPEN);
        }

        @Test
        void 오픈_시각이_마감_시각과_같거나_뒤면_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_PERIOD, () -> Coupon.create("x", 10, CLOSES_AT, CLOSES_AT, NOW));
        }

        @Test
        void 이미_마감된_쿠폰은_400() {
            assertInvalid(CouponErrorCode._COUPON_INVALID_PERIOD, () -> Coupon.create("x", 10,
                    NOW.minusDays(2), NOW.minusDays(1), NOW));
        }
    }

    @Test
    void 발급은_오픈_시각부터_마감_직전까지만_가능() {
        Coupon coupon = coupon(100);
        assertInvalid(CouponErrorCode._COUPON_NOT_OPEN, () -> coupon.validateIssuePeriod(OPENS_AT.minusNanos(1)));
        coupon.validateIssuePeriod(OPENS_AT);
        coupon.validateIssuePeriod(CLOSES_AT.minusNanos(1));
        assertInvalid(CouponErrorCode._COUPON_CLOSED, () -> coupon.validateIssuePeriod(CLOSES_AT));
    }

    @Test
    void 관리자_특별_쿠폰은_전체_상품_30퍼센트_상한_없음() {
        Coupon coupon = coupon(100);
        assertThat(coupon.getCategoryId()).isNull();
        assertThat(coupon.getDiscountType()).isEqualTo(DiscountType.PERCENTAGE);
        assertThat(coupon.getDiscountValue()).isEqualByComparingTo("30");
        assertThat(coupon.getMaxDiscountAmount()).isNull();
    }

    @Test
    void 매일_회차_쿠폰은_대분류_전용_15퍼센트_최대_5천원() {
        Coupon coupon = Coupon.createDaily("12시 과자·간식 할인 쿠폰", 1L, 100, OPENS_AT, CLOSES_AT, NOW);
        assertThat(coupon.getCategoryId()).isEqualTo(1L);
        assertThat(coupon.getDiscountType()).isEqualTo(DiscountType.PERCENTAGE);
        assertThat(coupon.getDiscountValue()).isEqualByComparingTo("15");
        assertThat(coupon.getMaxDiscountAmount()).isEqualTo(5_000L);
        assertThat(coupon.getIssuedQuantity()).isZero();
    }

    private static void assertInvalid(CouponErrorCode expected, Runnable create) {
        assertThatThrownBy(create::run)
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getErrorReasonHttpStatus().code())
                .isEqualTo(expected.getCode());
    }
}
