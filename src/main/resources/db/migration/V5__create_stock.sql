-- 재고: product 와 1:1. 주문·입고마다 바뀌는 값이라 상품 마스터와 행을 분리해 락 범위를 좁힌다
CREATE TABLE IF NOT EXISTS stock (
    product_id  BIGINT      NOT NULL,
    quantity    INT         NOT NULL DEFAULT 5 COMMENT '생성값 (PricePolicy, 최소 5)',
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (product_id),
    CONSTRAINT fk_stock_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT chk_stock_quantity CHECK (quantity >= 0)
) ENGINE = InnoDB;

-- 재고 변동 이력. delta 는 증가 양수 / 차감 음수, quantity_after 는 변동 직후 stock.quantity.
-- 관리자 조회 API 는 범위에서 제외했지만 테이블은 유지한다 —
-- 동시성 실험에서 "어떤 순서로 몇 개씩 깎였는지" 를 보여주는 증거가 된다.
-- stock.quantity 만 보면 결과(음수)만 보이고 과정을 못 본다.
CREATE TABLE IF NOT EXISTS stock_history (
    id              BIGINT      NOT NULL AUTO_INCREMENT,
    product_id      BIGINT      NOT NULL,
    delta           INT         NOT NULL COMMENT '증가 양수, 차감 음수',
    quantity_after  INT         NOT NULL COMMENT '변동 직후 재고',
    reason          VARCHAR(20) NOT NULL COMMENT 'ORDER_PAID | ORDER_CANCELED | ADMIN_ADJUST',
    ref_id          BIGINT      NULL     COMMENT 'orders.id (ADMIN_ADJUST 는 NULL)',
    created_at      DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT chk_stock_history_delta CHECK (delta <> 0)
) ENGINE = InnoDB;
