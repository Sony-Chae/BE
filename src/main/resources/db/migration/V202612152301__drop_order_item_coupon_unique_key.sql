-- 쿠폰 1장이 대상 카테고리의 상품 여러 개에 걸리도록 바뀌어, 한 주문에서 쿠폰을 상품 1개로 제한하던 유니크 키를 지운다.
-- 할인 금액은 대상 상품끼리 나눠 order_item.discount_amount 에 적는다. 상품 하나에 쿠폰 1장인 것은 컬럼이 하나라 그대로다.
ALTER TABLE order_item
    DROP KEY uk_order_item_coupon;
