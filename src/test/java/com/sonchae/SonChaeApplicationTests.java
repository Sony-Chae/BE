package com.sonchae;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
class SonChaeApplicationTests {

    @Autowired JdbcTemplate jdbc;

    /** 결제 테스트가 주문·지갑을 모두 지우므로 개발용 DB 에 붙으면 안 된다 */
    @Test
    void 테스트는_전용_DB_를_쓴다() {
        assertThat(jdbc.queryForObject("SELECT DATABASE()", String.class)).isEqualTo("sonchae_test");
    }
}
