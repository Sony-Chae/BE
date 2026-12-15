package com.sonchae.coupon.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CouponHistoryTest {

    @Test
    void 사용_기한은_받은_시각부터_7일() {
        LocalDateTime issuedAt = LocalDateTime.of(2026, 12, 15, 14, 0, 1);

        CouponHistory history = CouponHistory.create(1L, 2L, issuedAt);

        assertThat(history.getIssuedAt()).isEqualTo(issuedAt);
        assertThat(history.getExpiresAt()).isEqualTo(LocalDateTime.of(2026, 12, 22, 14, 0, 1));
    }
}
