-- 쿠폰을 쓴 주문. 결제할 때 조건부 UPDATE 로 채우고(한 번만 쓰임), 결제 실패·주문 취소 때 NULL 로 돌린다.
-- FK 는 걸지 않는다: order_item → coupon_history 와 서로를 가리키게 되어 주문을 지울 수 없게 된다.

ALTER TABLE coupon_history
    ADD COLUMN used_order_id BIGINT NULL COMMENT '이 쿠폰을 쓴 주문 id. NULL 이면 아직 안 씀',
    ADD KEY idx_coupon_history_used_order (used_order_id);
