-- 재고: product 와 1:1. 주문·입고마다 바뀌는 값이라 상품 마스터와 행을 분리해 락 범위를 좁힌다
CREATE TABLE IF NOT EXISTS stock (
    product_id  BIGINT      NOT NULL,
    quantity    INT         NOT NULL DEFAULT 5 COMMENT '생성값 (PricePolicy, 최소 5)',
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (product_id),
    CONSTRAINT fk_stock_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT chk_stock_quantity CHECK (quantity >= 0)
) ENGINE = InnoDB;
