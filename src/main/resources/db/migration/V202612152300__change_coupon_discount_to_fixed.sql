-- 쿠폰을 정률(%)에서 정액(원)으로 바꾼다. 새 쿠폰은 앱(Coupon.create / createDaily)이 같은 값으로 저장한다.
--   카테고리 쿠폰 : 그 대분류 상품 합계 10,000원 이상이면 3,000원 할인
--   특별 쿠폰     : 전체 상품 합계 30,000원 이상이면 5,000원 할인 (category_id 가 NULL)
UPDATE coupon
SET discount_type       = 'FIXED',
    discount_value      = IF(category_id IS NULL, 5000, 3000),
    min_order_amount    = IF(category_id IS NULL, 30000, 10000),
    max_discount_amount = NULL;
