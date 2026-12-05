package com.sonchae.global.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LikeEscaperTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "두부|두부",
            "100%|100\\%",
            "a_b|a\\_b",
            "c:\\d|c:\\\\d",
    })
    void LIKE_특수문자는_글자_그대로_찾도록_이스케이프한다(String input, String expected) {
        assertThat(LikeEscaper.escape(input)).isEqualTo(expected);
    }

    @org.junit.jupiter.api.Test
    void null_은_null() {
        assertThat(LikeEscaper.escape(null)).isNull();
    }
}
