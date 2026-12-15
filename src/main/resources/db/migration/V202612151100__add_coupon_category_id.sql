-- 쿠폰 적용 대상 카테고리. NULL 이면 전체 상품 (관리자가 만드는 30% 특별 쿠폰).
-- 매일 회차 쿠폰은 대분류(depth=1) 하나를 가리키는 15% 할인(최대 5,000원) 쿠폰이다 (Coupon.createDaily).
-- 상품은 소분류에 속하므로, 주문에 적용할 때는 상품 소분류의 parent_id 와 비교한다.

ALTER TABLE coupon
    ADD COLUMN category_id BIGINT NULL COMMENT '적용 대상 대분류. NULL 은 전체 상품' AFTER name,
    ADD CONSTRAINT fk_coupon_category FOREIGN KEY (category_id) REFERENCES category (id);
