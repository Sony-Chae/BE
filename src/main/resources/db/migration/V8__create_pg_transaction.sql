-- 외부 PG 거래. 충전(wallet_charge)과 토스 바로결제(order_payment)가 공유한다.
-- 지갑에도 주문에도 속하지 않아 파일을 따로 뒀고, 두 쪽이 FK 로 참조하므로 먼저 생성된다.
--
-- 복구 배치가 한 테이블만 스캔하면 되도록 분리했다. 충전·결제에 PG 컬럼을 각각 복붙하면
-- 9개가 두 벌이 되고 미정합 탐지 로직도 두 벌이 된다.
--
-- status 에 PG 용어를 쓰지 않는다 — PG 마다 상태값이 달라서, 우리 값으로 두고 코드에서 매핑한다.
-- pg_status 를 따로 두는 이유: 우리 status 와 비교해 "PG 는 승인했는데 우리 DB 는 반영 못 한"
-- 사고를 기계적으로 찾는다.
--   SELECT * FROM pg_transaction WHERE pg_status = 'DONE' AND status = 'REQUESTED'
CREATE TABLE IF NOT EXISTS pg_transaction (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    pg_provider      VARCHAR(20)  NOT NULL COMMENT 'TOSS. PG 를 추가하면 값만 늘고 DDL 은 안 바꾼다',
    purpose          VARCHAR(20)  NOT NULL COMMENT 'WALLET_CHARGE | ORDER_PAYMENT — PG 가 두 목적에 쓰이므로 구분',
    pg_order_id      VARCHAR(64)  NOT NULL COMMENT '우리가 생성해 PG 에 넘기는 주문번호',
    pg_payment_key   VARCHAR(200) NULL     COMMENT 'PG 발급. 승인 전 NULL. 환불할 때 이 키로 호출한다',
    amount           INT          NOT NULL COMMENT '요청 금액. 승인 응답의 금액과 비교해 위조를 막는 원본',
    status           VARCHAR(20)  NOT NULL DEFAULT 'REQUESTED'
                                  COMMENT 'REQUESTED | APPROVED | FAILED | CANCELED | EXPIRED',
    pg_status        VARCHAR(30)  NULL     COMMENT 'PG 가 말하는 상태 원문',
    pg_method        VARCHAR(30)  NULL     COMMENT 'PG 가 알려주는 실제 수단 (카드/계좌이체/간편결제)',
    failure_code     VARCHAR(50)  NULL,
    failure_message  VARCHAR(255) NULL,
    raw_response     JSON         NULL     COMMENT 'PG 응답 원문 전체. 분쟁의 증거이자 파싱 오류 복구 수단',
    requested_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    approved_at      DATETIME(6)  NULL,
    last_synced_at   DATETIME(6)  NULL     COMMENT 'PG 와 마지막으로 상태를 맞춰본 시각',
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_pg_tx_order_id (pg_order_id),
    UNIQUE KEY uk_pg_tx_payment_key (pg_payment_key) COMMENT '같은 결제키로 두 번 처리 못 하게',
    CONSTRAINT chk_pg_tx_amount CHECK (amount > 0)
) ENGINE = InnoDB;

-- 웹훅 수신 로그. 중복으로 왔는지·순서가 뒤바뀌었는지·파싱을 틀렸는지를 사후에 알 수 있다.
-- pg_transaction 에 FK 를 걸지 않는다 — 우리가 모르는 거래의 웹훅이 와도 수신 자체는 성공해야 한다.
CREATE TABLE IF NOT EXISTS pg_webhook_log (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    pg_provider     VARCHAR(20)  NOT NULL,
    pg_order_id     VARCHAR(64)  NULL     COMMENT '매칭용. 우리가 모르는 값일 수도 있다',
    pg_payment_key  VARCHAR(200) NULL,
    event_type      VARCHAR(50)  NULL,
    raw_body        JSON         NOT NULL COMMENT '웹훅 원문 전체',
    received_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at    DATETIME(6)  NULL,
    process_result  VARCHAR(20)  NULL     COMMENT 'APPLIED | DUPLICATE | UNMATCHED | ERROR',
    PRIMARY KEY (id)
) ENGINE = InnoDB;
