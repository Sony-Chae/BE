package com.sonchae.coupon.mapper.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.exception.GeneralException;
import java.time.LocalDateTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

class CouponCursorTest {

    @Test
    void encode_한_값을_decode_하면_같은_커서() {
        CouponCursor cursor = new CouponCursor(LocalDateTime.of(2026, 12, 8, 12, 0, 0, 123_456_000), 42L);
        assertThat(CouponCursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @Test
    void 정각_시각도_왕복된다() {
        CouponCursor cursor = new CouponCursor(LocalDateTime.of(2026, 12, 8, 12, 0), 1L);
        assertThat(CouponCursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"!!!", "bm9waXBl", "MjAyNi0xMi0wOFQxMjowMHxhYmM"}) // Base64 아님, 구분자 없음, id 숫자 아님
    void 형식이_틀리면_400(String encoded) {
        assertThatThrownBy(() -> CouponCursor.decode(encoded)).isInstanceOf(GeneralException.class);
    }
}
