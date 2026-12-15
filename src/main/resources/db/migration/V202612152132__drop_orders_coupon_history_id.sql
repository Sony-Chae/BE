-- 주문당 쿠폰 1장 구조의 연결점. 쿠폰이 상품 단위(order_item.coupon_history_id)로 바뀌어 지운다.
-- 이 컬럼에 값을 쓰는 코드는 없었다 (항상 NULL).

ALTER TABLE orders
    DROP FOREIGN KEY fk_orders_coupon_history,
    DROP KEY uk_orders_coupon_history,
    DROP COLUMN coupon_history_id;
