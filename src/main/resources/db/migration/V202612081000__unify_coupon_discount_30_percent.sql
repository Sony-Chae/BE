-- 쿠폰은 전부 30% 할인권으로 통일한다. 최소 주문 금액·최대 할인 금액 조건은 두지 않는다.
-- 새 쿠폰은 앱(Coupon.create)이 같은 값으로 저장한다.
UPDATE coupon
SET discount_type = 'PERCENTAGE',
    discount_value = 30,
    min_order_amount = NULL,
    max_discount_amount = NULL;
