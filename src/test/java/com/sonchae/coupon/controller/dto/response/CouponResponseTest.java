package com.sonchae.coupon.controller.dto.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CouponResponseTest {

    private static final LocalDateTime OPENS_AT = LocalDateTime.of(2026, 12, 7, 12, 0);

    @Test
    void 오픈까지_남은_초() {
        assertThat(CouponResponse.secondsUntilOpen(OPENS_AT, OPENS_AT.minusHours(1))).isEqualTo(3600);
    }

    @Test
    void 남은_시간이_1초_미만이어도_0_이_아니라_1_로_올림() {
        assertThat(CouponResponse.secondsUntilOpen(OPENS_AT, OPENS_AT.minusNanos(300_000_000))).isEqualTo(1);
    }

    @Test
    void 오픈했으면_0() {
        assertThat(CouponResponse.secondsUntilOpen(OPENS_AT, OPENS_AT)).isZero();
        assertThat(CouponResponse.secondsUntilOpen(OPENS_AT, OPENS_AT.plusMinutes(5))).isZero();
    }
}
