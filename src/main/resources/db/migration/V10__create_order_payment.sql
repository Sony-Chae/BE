-- 주문 결제 시도. 수단과 무관하게 모든 주문 결제가 여기 남는다.
-- 실패 후 재시도가 있으므로 주문 1건에 여러 행이 쌓인다.
--
-- method = WALLET 은 잔액 차감 (외부 호출 없음), TOSS 는 토스 바로결제.
-- pg_transaction_id 가 NULL 인 것은 "이 결제는 외부 PG 를 거치지 않았다"는 사실 자체를 표현한다.
--
-- "한 주문이 두 번 결제되는 것" 은 이 테이블의 유니크로 막지 않는다
-- (MySQL 에 부분 유니크 인덱스가 없어 status = 'PAID' 인 행만 유니크로 묶을 수 없다).
-- 대신 결제 트랜잭션에서 주문 상태 전이를 조건부 UPDATE 로 처리하고 적용 행 수를 확인한다:
--   UPDATE orders SET status = 'PAID' WHERE id = ? AND status = 'PENDING'
--   → 0 행이면 이미 결제됐거나 만료된 것이므로 거절한다.
--
-- 환불은 동일 수단 환불 — 잔액 결제는 잔액 복구(내부), 토스 결제는 토스 취소 API.
-- 전체 취소만 지원한다 (부분 취소는 범위 제외).
CREATE TABLE IF NOT EXISTS order_payment (
    id                 BIGINT      NOT NULL AUTO_INCREMENT,
    order_id           BIGINT      NOT NULL,
    method             VARCHAR(20) NOT NULL COMMENT 'WALLET | TOSS',
    pg_transaction_id  BIGINT      NULL     COMMENT 'method = TOSS 일 때만. WALLET 은 NULL',
    status             VARCHAR(20) NOT NULL DEFAULT 'READY'
                                   COMMENT 'READY | PAID | FAILED | CANCELED',
    amount             INT         NOT NULL COMMENT '시도 시점 orders.total_amount 스냅샷',
    fail_code          VARCHAR(50) NULL     COMMENT '우리 에러 코드 (잔액부족·품절 등). PG 실패 사유는 pg_transaction 쪽',
    approved_at        DATETIME(6) NULL,
    canceled_at        DATETIME(6) NULL     COMMENT '환불 시각',
    created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_payment_pg_tx (pg_transaction_id),
    KEY idx_order_payment_order (order_id) COMMENT 'FK 필수. 복합 인덱스는 04단계에서',
    CONSTRAINT fk_order_payment_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_order_payment_pg_tx FOREIGN KEY (pg_transaction_id) REFERENCES pg_transaction (id),
    CONSTRAINT chk_order_payment_amount CHECK (amount >= 0)
) ENGINE = InnoDB;
