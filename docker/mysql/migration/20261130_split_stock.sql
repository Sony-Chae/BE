-- 기존 DB(볼륨이 이미 있어 init 스크립트가 다시 돌지 않는 경우)용: product.stock_quantity → stock 테이블
-- 실행: docker compose exec -T mysql mysql -u<user> -p<password> <db> < docker/mysql/migration/20261130_split_stock.sql
CREATE TABLE IF NOT EXISTS stock (
    product_id  BIGINT      NOT NULL,
    quantity    INT         NOT NULL DEFAULT 5 COMMENT '생성값 (PricePolicy, 최소 5)',
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (product_id),
    CONSTRAINT fk_stock_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT chk_stock_quantity CHECK (quantity >= 0)
) ENGINE = InnoDB;

-- 기존 품절(0)·소량 재고는 최소 재고 5개로 올려서 옮긴다
INSERT IGNORE INTO stock (product_id, quantity)
SELECT id, GREATEST(stock_quantity, 5) FROM product;

ALTER TABLE product DROP COLUMN stock_quantity;
