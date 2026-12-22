package com.sonchae.payment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sonchae.payment.controller.dto.request.ChargeStartRequest;
import com.sonchae.payment.controller.dto.response.ChargeStartResponse;
import jakarta.validation.Validator;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 충전 시작(TX1) 검증. <b>결제창을 띄우기 전에 거래가 DB 에 남는지</b>를 본다 —
 * 이게 있어야 "토스는 승인했는데 우리는 그 거래를 아예 모른다" 가 불가능해진다.
 *
 * <p>테이블을 지우지 않고 <b>증감으로 판정</b>한다. 전역 DELETE 는 로컬 개발 데이터를 날리고
 * 테스트 클래스 병렬 실행을 막는다.
 */
@SpringBootTest
@DisplayName("충전 시작 (TX1)")
class ChargeStartTest {

    private static final int AMOUNT = 10_000;

    @Autowired ChargeService chargeService;
    @Autowired ChargeProcessor chargeProcessor;
    @Autowired Validator validator;
    @Autowired JdbcTemplate jdbc;

    private Long userId;

    @BeforeEach
    void setUp() {
        userId = jdbc.queryForObject("SELECT id FROM users ORDER BY id LIMIT 1", Long.class);
    }

    @Test
    @DisplayName("거래와 충전 시도가 함께 생기고 FK 로 연결된다")
    void 두_행이_생긴다() {
        ChargeStartResponse response = chargeService.start(userId, new ChargeStartRequest(AMOUNT));

        // pg_transaction 과 wallet_charge 가 1:1 로 이어졌는지 조인으로 확인한다
        var row = jdbc.queryForMap("""
                SELECT t.purpose, t.pg_provider, t.status AS tx_status, t.amount AS tx_amount,
                       t.pg_payment_key, c.status AS charge_status, c.amount AS charge_amount, c.user_id
                  FROM pg_transaction t
                  JOIN wallet_charge c ON c.pg_transaction_id = t.id
                 WHERE t.pg_order_id = ?""", response.orderId());

        assertThat(row.get("purpose")).isEqualTo("WALLET_CHARGE");
        assertThat(row.get("pg_provider")).isEqualTo("TOSS");
        assertThat(row.get("tx_status")).isEqualTo("REQUESTED");
        assertThat(row.get("charge_status")).isEqualTo("READY");
        assertThat(row.get("tx_amount")).isEqualTo(AMOUNT);
        assertThat(row.get("charge_amount")).isEqualTo(AMOUNT);
        assertThat(row.get("user_id")).isEqualTo(userId);
        // 결제창 인증 전이므로 아직 없다. confirm 요청에서 받아 채운다
        assertThat(row.get("pg_payment_key")).isNull();
    }

    @Test
    @DisplayName("응답 orderId 가 UUID v4 형식이다 — 토스 제약(6~64자)과 멱등키를 동시에 만족한다")
    void orderId_형식() {
        ChargeStartResponse response = chargeService.start(userId, new ChargeStartRequest(AMOUNT));

        assertThat(UUID.fromString(response.orderId())).hasToString(response.orderId());
        assertThat(response.orderId().length()).isBetween(6, 64);
        assertThat(response.orderId()).matches("[A-Za-z0-9\\-_=]+");   // 토스 허용 문자
        assertThat(response.amount()).isEqualTo(AMOUNT);
        assertThat(response.orderName()).isEqualTo("잔액 충전");
    }

    @Test
    @DisplayName("두 번 호출하면 서로 다른 거래가 된다 — 버려진 시도를 막지 않는다")
    void 중복_호출을_막지_않는다() {
        String first = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();
        String second = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();

        assertThat(first).isNotEqualTo(second);
        assertThat(countByOrderId(first)).isEqualTo(1);
        assertThat(countByOrderId(second)).isEqualTo(1);
    }

    @Test
    @DisplayName("같은 주문번호는 두 거래가 될 수 없다 — DB 가 막는다")
    void 주문번호는_유일하다() {
        String orderId = chargeService.start(userId, new ChargeStartRequest(AMOUNT)).orderId();

        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO pg_transaction (pg_provider, purpose, pg_order_id, amount, status) "
                        + "VALUES ('TOSS', 'WALLET_CHARGE', ?, ?, 'REQUESTED')", orderId, AMOUNT))
                .isInstanceOf(DataIntegrityViolationException.class);   // uk_pg_tx_order_id
    }

    @Test
    @DisplayName("한쪽만 남지 않는다 — 충전 기록이 실패하면 거래도 롤백된다")
    void 두_INSERT_는_원자적이다() {
        long before = countTransactions();

        // user_id NOT NULL 위반으로 두 번째 INSERT 를 실패시킨다
        assertThatThrownBy(() -> chargeProcessor.start(null, AMOUNT))
                .isInstanceOf(DataIntegrityViolationException.class);

        // pg_transaction 만 남으면 "충전 없는 고아 거래" 가 되어 대사가 반영 대상을 못 찾는다
        assertThat(countTransactions()).isEqualTo(before);
    }

    @Test
    @DisplayName("10,000원 미만과 누락은 검증에서 걸린다")
    void 금액_검증() {
        assertThat(validator.validate(new ChargeStartRequest(9_999))).hasSize(1);
        assertThat(validator.validate(new ChargeStartRequest(1_000))).hasSize(1);
        assertThat(validator.validate(new ChargeStartRequest(null))).hasSize(1);
        assertThat(validator.validate(new ChargeStartRequest(10_000))).isEmpty();
    }

    @Test
    @DisplayName("10,000원 단위가 아니면 검증에서 걸린다 — 부족분만 딱 맞춘 충전을 받지 않는다")
    void 단위_검증() {
        assertThat(validator.validate(new ChargeStartRequest(13_500)))
                .extracting(v -> v.getMessage())
                .containsExactly("충전 금액은 10,000원 단위여야 합니다.");
        assertThat(validator.validate(new ChargeStartRequest(20_000))).isEmpty();
        assertThat(validator.validate(new ChargeStartRequest(2_000_000))).isEmpty();
    }

    private int countByOrderId(String orderId) {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM pg_transaction t JOIN wallet_charge c ON c.pg_transaction_id = t.id "
                        + "WHERE t.pg_order_id = ?", Integer.class, orderId);
    }

    private long countTransactions() {
        return jdbc.queryForObject("SELECT COUNT(*) FROM pg_transaction", Long.class);
    }
}
