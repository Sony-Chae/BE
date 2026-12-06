-- 지갑 — 잔액·원장·충전
--   wallet          지금 얼마 있나        (회원당 1행, 원장 합계의 스냅샷)
--   wallet_ledger   잔액이 왜 이렇게 됐나  (잔액이 변했을 때만)
--   wallet_charge   언제 얼마 충전했나
--
-- wallet_charge 가 pg_transaction(V8__create_pg_transaction.sql)을 FK 로 참조한다.

-- 현재 잔액 = 원장 합계의 스냅샷. 조회마다 전체 합산을 피하려고 따로 들고 간다.
-- 결제·충전 트랜잭션에서 이 행을 잡아 동시 결제를 직렬화한다 (락은 측정 후에 넣는다).
-- chk_wallet_balance 가 음수 잔액을 DB 레벨에서 최종 차단한다.
CREATE TABLE IF NOT EXISTS wallet (
    user_id     BIGINT      NOT NULL,
    balance     INT         NOT NULL DEFAULT 0,
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT chk_wallet_balance CHECK (balance >= 0)
) ENGINE = InnoDB;

-- 잔액이 변한 사건만 한 줄씩. 확정된 것만 적는다 (시도·실패는 wallet_charge·order_payment 쪽).
-- 토스 바로결제는 잔액을 거치지 않으므로 여기 들어오지 않는다.
--
-- uk_ledger_ref: 같은 건에 같은 종류를 두 번 기록 못 하게 → confirm 과 웹훅이 같이 와도 이중 적립 없음
-- balance_after: 잔액이 어긋났을 때 어느 줄에서 깨졌는지 추적용
CREATE TABLE IF NOT EXISTS wallet_ledger (
    id             BIGINT      NOT NULL AUTO_INCREMENT,
    user_id        BIGINT      NOT NULL,
    type           VARCHAR(20) NOT NULL COMMENT 'CHARGE | PAYMENT | REFUND',
    amount         INT         NOT NULL COMMENT '증가 양수, 감소 음수',
    balance_after  INT         NOT NULL COMMENT '이 기록 직후 잔액',
    ref_type       VARCHAR(20) NOT NULL COMMENT 'WALLET_CHARGE | ORDER',
    ref_id         BIGINT      NOT NULL COMMENT 'wallet_charge.id 또는 orders.id — 가리키는 테이블이 둘이라 FK 못 걺',
    created_at     DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ledger_ref (ref_type, ref_id, type)
) ENGINE = InnoDB;

-- 충전 요청. 결제창 띄우기 전 READY → successUrl 에서 confirm 되면 DONE.
-- 주문과 연결하지 않는다 (충전은 독립 행위). 충전 취소는 범위에서 제외했다.
--
-- status 가 pg_transaction.status 와 중복처럼 보이지만 다른 것을 뜻한다 —
-- 이쪽은 "잔액에 반영했나", 저쪽은 "PG 가 승인했나". 둘이 어긋난 상태가 바로 복구 대상이다.
-- 나중에 PG 없는 충전(관리자 보상 지급)이 생기면 pg_transaction_id 를 NULL 허용으로 완화한다.
CREATE TABLE IF NOT EXISTS wallet_charge (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    user_id            BIGINT      NOT NULL,
    pg_transaction_id  BIGINT      NOT NULL COMMENT '1:1. 지금은 모든 충전이 PG 를 거친다',
    amount             INT         NOT NULL COMMENT '자유 금액. 최소값만 검증하고 단위는 강제하지 않는다',
    status             VARCHAR(20) NOT NULL DEFAULT 'READY'
                                   COMMENT 'READY | DONE | FAILED — 잔액 반영 여부',
    confirmed_at       DATETIME(6) NULL,
    created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_wallet_charge_pg_tx (pg_transaction_id),
    CONSTRAINT fk_wallet_charge_pg_tx FOREIGN KEY (pg_transaction_id) REFERENCES pg_transaction (id),
    CONSTRAINT chk_wallet_charge_amount CHECK (amount > 0)
) ENGINE = InnoDB;
