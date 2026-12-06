-- 주문. status 전이: PENDING(주문서) → PAID | CANCELED | EXPIRED
--
-- 금액은 전부 서버가 계산해 저장한다 (원 단위 정수). 클라이언트가 보낸 금액은 신뢰하지 않는다.
--   total_amount = items_amount - discount_amount + shipping_amount
--
-- 쿠폰: 할인 규칙이 아직 coupon 테이블에 없으므로 연결점만 둔다.
--   discount_amount 에 적용 결과를 스냅샷으로 박고, 어떤 발급분을 썼는지는 coupon_history_id 로 가리킨다.
--   uk_orders_coupon_history 가 "발급분 1건 = 주문 1건" 을 DB 레벨에서 보장한다.
--   주문 취소 시 coupon_history_id 를 NULL 로 돌려 쿠폰을 반환한다 (MySQL UNIQUE 는 NULL 중복 허용).
--
-- 배송지는 범위에서 제외했다 (주문 구현에도 넣지 않는다).
CREATE TABLE IF NOT EXISTS orders (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    user_id            BIGINT       NOT NULL,
    status             VARCHAR(20)  NOT NULL DEFAULT 'PENDING'
                                    COMMENT 'PENDING | PAID | CANCELED | EXPIRED',

    items_amount       INT          NOT NULL COMMENT '상품 합계 (order_item 의 unit_price * quantity 합)',
    discount_amount    INT          NOT NULL DEFAULT 0 COMMENT '쿠폰 할인 스냅샷',
    shipping_amount    INT          NOT NULL DEFAULT 0 COMMENT '배송비',
    total_amount       INT          NOT NULL COMMENT '최종 결제 금액',

    coupon_history_id  BIGINT       NULL COMMENT '사용한 쿠폰 발급분. 미적용·취소 시 NULL',

    expires_at         DATETIME(6)  NOT NULL COMMENT '주문서 유효시각. 지나면 결제 시 ORDER_NOT_PAYABLE',
    paid_at            DATETIME(6)  NULL,
    canceled_at        DATETIME(6)  NULL,
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_orders_coupon_history (coupon_history_id),
    CONSTRAINT fk_orders_coupon_history FOREIGN KEY (coupon_history_id) REFERENCES coupon_history (id),
    CONSTRAINT chk_orders_total CHECK (total_amount >= 0),
    CONSTRAINT chk_orders_discount CHECK (discount_amount >= 0)
) ENGINE = InnoDB;

-- 주문 상품. 상품명·정가·적용단가를 주문 시점 값으로 복사해 둔다 (product.price 나 할인 회차가 바뀌어도 과거 주문이 흔들리지 않게).
--
-- 금액 구성 (상품 할인과 쿠폰 할인은 다른 것이다)
--   상품 금액(정가)  Σ original_price * quantity
--   상품 할인        Σ (original_price - unit_price) * quantity      product_discount 에서 온다
--   소계            Σ unit_price * quantity          = orders.items_amount
--   쿠폰 할인        Σ discount_amount                = orders.discount_amount
--
-- 할인율은 저장하지 않는다. discounted_price 가 10원 단위 반올림이라 역산이 어긋날 수 있지만
-- (정가 105원 10% 할인 -> 90원, 역산 14.3%), 금액은 항상 정확하므로 금액만 남긴다.
-- 이미지는 변동이 의미 없으므로 스냅샷하지 않고 product 와 조인해서 쓴다.
CREATE TABLE IF NOT EXISTS order_item (
    id            BIGINT       NOT NULL AUTO_INCREMENT,
    order_id      BIGINT       NOT NULL,
    product_id    BIGINT       NOT NULL,
    product_name  VARCHAR(500) NOT NULL COMMENT '주문 시점 스냅샷',
    original_price INT         NOT NULL COMMENT '주문 시점 정가 (product.price)',
    unit_price    INT          NOT NULL COMMENT '주문 시점 적용 단가 (상품 할인 반영. 할인 없으면 정가와 같다)',
    quantity      INT          NOT NULL,
    discount_amount INT        NOT NULL DEFAULT 0 COMMENT '쿠폰 할인 안분액 (상품 금액 비율로 나눈 값). 부분 취소 시 환불액 계산 기준',
    PRIMARY KEY (id),
    UNIQUE KEY uk_order_item (order_id, product_id),
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT chk_order_item_quantity CHECK (quantity > 0)
) ENGINE = InnoDB;
