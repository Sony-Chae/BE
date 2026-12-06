-- 장바구니: (user_id, product_id) 유니크라 같은 상품을 연타로 담아도 행이 늘지 않고 수량만 올라간다 (UPSERT).
-- 재고는 여기서 잡지 않는다. 담기 시점에는 검증만 하고, 실제 차감은 결제 트랜잭션에서 한다.
CREATE TABLE IF NOT EXISTS cart_item (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    user_id     BIGINT      NOT NULL,
    product_id  BIGINT      NOT NULL,
    quantity    INT         NOT NULL COMMENT '최종값. 증감이 아니라 항상 최종 수량을 받는다',
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_cart_user_product (user_id, product_id),
    CONSTRAINT chk_cart_quantity CHECK (quantity > 0)
) ENGINE = InnoDB;
