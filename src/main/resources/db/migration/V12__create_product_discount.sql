-- 상품 할인: 3일마다 재고 있는 상품 3,000개를 골라 10~20% 할인한다 (ProductDiscountScheduler).
-- 회차마다 테이블을 통째로 갈아끼우므로 product 마스터와 분리했다.
-- discounted_price 는 price * (100 - discount_rate) / 100 을 1의 자리에서 반올림한 값 (회차 시작 시점 스냅샷).
CREATE TABLE IF NOT EXISTS product_discount (
    product_id        BIGINT      NOT NULL,
    discount_rate     TINYINT     NOT NULL COMMENT '할인율 (%)',
    discounted_price  INT         NOT NULL COMMENT '할인가 (10원 단위 반올림)',
    started_at        DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) COMMENT '이번 할인 회차 시작 시각',
    PRIMARY KEY (product_id),
    CONSTRAINT fk_product_discount_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT chk_product_discount_rate CHECK (discount_rate BETWEEN 1 AND 99),
    CONSTRAINT chk_product_discount_price CHECK (discounted_price >= 0)
) ENGINE = InnoDB;
