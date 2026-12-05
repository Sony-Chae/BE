-- 이미 떠 있는 DB 의 order_item 에 original_price(주문 시점 정가)를 추가한다.
-- 새로 띄우는 DB 는 init/07_order.sql 이 만든다.
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/migration/20261205_add_order_item_original_price.sql
--
-- 배경: product_discount 가 생겨 unit_price 의 뜻이 "정가" 에서 "적용 단가(할인가)" 로 바뀌었다.
--       정가를 남기지 않으면 "정가 얼마를 얼마 할인해 팔았나" 를 복원할 수 없다
--       (할인 회차는 3일마다 갈리고 product.price 도 바뀔 수 있다).
--
-- 기존 행이 없는 상태라 DEFAULT 없이 추가한다. 주문 데이터가 있는 DB 라면
-- 먼저 NULL 허용으로 추가하고 unit_price 로 채운 뒤 NOT NULL 로 바꾼다.

ALTER TABLE order_item
    ADD COLUMN original_price INT NOT NULL COMMENT '주문 시점 정가 (product.price)' AFTER product_name;
