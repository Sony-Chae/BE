-- 이미 떠 있는 DB 에 product_discount 테이블을 추가한다 (새로 띄우는 DB 는 init/12_product_discount.sql 이 만든다).
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/migration/20261204_add_product_discount.sql
-- 첫 할인 회차는 앱이 뜰 때 ProductDiscountScheduler 가 채운다.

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
