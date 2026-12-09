package com.sonchae.order.mapper.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.exception.GeneralException;
import org.junit.jupiter.api.Test;

class OrderCursorTest {

    @Test
    void 인코딩_디코딩_왕복() {
        OrderCursor cursor = new OrderCursor(12345L);
        assertThat(OrderCursor.decode(cursor.encode()).id()).isEqualTo(12345L);
    }

    @Test
    void 인코딩_결과는_id_가_그대로_보이지_않는다() {
        assertThat(new OrderCursor(12345L).encode()).doesNotContain("12345");
    }

    @Test
    void Base64_가_아니면_400() {
        assertThatThrownBy(() -> OrderCursor.decode("!!!not-base64!!!"))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 숫자가_아니면_400() {
        String notNumber = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("abc".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        assertThatThrownBy(() -> OrderCursor.decode(notNumber))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 빈_문자열이면_400() {
        assertThatThrownBy(() -> OrderCursor.decode("")).isInstanceOf(GeneralException.class);
    }
}
