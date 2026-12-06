package com.sonchae.wallet.mapper.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.global.payload.exception.GeneralException;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.api.Test;

class LedgerCursorTest {

    @Test
    void 인코딩_디코딩_왕복() {
        assertThat(LedgerCursor.decode(new LedgerCursor(987L).encode()).id()).isEqualTo(987L);
    }

    @Test
    void 인코딩_결과에_id_가_그대로_보이지_않는다() {
        assertThat(new LedgerCursor(987L).encode()).doesNotContain("987");
    }

    @Test
    void Base64_가_아니면_400() {
        assertThatThrownBy(() -> LedgerCursor.decode("!!!")).isInstanceOf(GeneralException.class);
    }

    @Test
    void 숫자가_아니면_400() {
        String notNumber = Base64.getUrlEncoder().withoutPadding()
                .encodeToString("abc".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> LedgerCursor.decode(notNumber)).isInstanceOf(GeneralException.class);
    }
}
