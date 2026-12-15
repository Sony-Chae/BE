-- 상품마다 쿠폰을 1장씩 붙인다 (한 주문에 쿠폰 여러 장 가능). 주문서에서 고른 쿠폰을 적어 두는 자리다.
-- 같은 쿠폰이 여러 주문서에 적힐 수 있다 (주문서만 만들고 나가는 경우). 실제 사용 여부는 coupon_history.used_order_id 가 정한다.
-- uk_order_item_coupon: 한 주문 안에서 쿠폰 1장은 상품 1개에만. NULL(쿠폰 없음)은 여러 개 가능하다.

ALTER TABLE order_item
    ADD COLUMN coupon_history_id BIGINT NULL COMMENT '이 상품에 적용한 쿠폰 발급분. 미적용은 NULL',
    ADD UNIQUE KEY uk_order_item_coupon (order_id, coupon_history_id),
    ADD CONSTRAINT fk_order_item_coupon_history FOREIGN KEY (coupon_history_id) REFERENCES coupon_history (id);
