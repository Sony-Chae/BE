package com.sonchae.coupon.constants;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class MyCouponStatusTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 9, 12, 0);

    @Test
    void 쓰인_쿠폰은_만료가_지나도_USED() {
        assertThat(MyCouponStatus.of(true, NOW.minusDays(1), NOW)).isEqualTo(MyCouponStatus.USED);
    }

    @Test
    void 안_쓰였고_만료_시각이_지나면_EXPIRED() {
        assertThat(MyCouponStatus.of(false, NOW, NOW)).isEqualTo(MyCouponStatus.EXPIRED);
    }

    @Test
    void 안_쓰였고_만료_전이거나_만료가_없으면_AVAILABLE() {
        assertThat(MyCouponStatus.of(false, NOW.plusSeconds(1), NOW)).isEqualTo(MyCouponStatus.AVAILABLE);
        assertThat(MyCouponStatus.of(false, null, NOW)).isEqualTo(MyCouponStatus.AVAILABLE);
    }
}
