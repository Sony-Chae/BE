-- 홈 판매 순위 시연용 주문. 대분류(1~11)마다 재고 있는 상품 1개, 과자(1)만 2개를 골라 12건을 넣는다.
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae --default-character-set=utf8mb4 sonchae < docker/mysql/experiment/20261215_best_seller_demo.sql
-- 원복:  20261215_best_seller_demo_revert.sql
--
-- - 시연용 주문은 user_id = 0 (없는 회원) 이다. 누구의 주문 내역에도 나오지 않고, 원복 때 이것만 지운다
-- - 순위에만 쓰는 데이터라 결제·원장·재고는 건드리지 않는다
-- - 판매 수량은 130 부터 10 씩 줄어든다. 실행 후 1분 안에 순위에 반영된다
-- - 결제 테스트를 로컬 DB 로 돌리면 주문을 모두 지우므로, 그 뒤에는 다시 실행한다

SET NAMES utf8mb4;

START TRANSACTION;

DELETE oi FROM order_item oi JOIN orders o ON o.id = oi.order_id WHERE o.user_id = 0;
DELETE FROM orders WHERE user_id = 0;

CREATE TEMPORARY TABLE demo_item AS
SELECT product_id, product_name, price, unit_price, ROW_NUMBER() OVER (ORDER BY rn, top_id) AS no
FROM (SELECT p.id                                  AS product_id,
             p.name                                AS product_name,
             p.price                               AS price,
             COALESCE(d.discounted_price, p.price) AS unit_price,
             c.parent_id                           AS top_id,
             ROW_NUMBER() OVER (PARTITION BY c.parent_id ORDER BY CHAR_LENGTH(p.name), p.id) AS rn
      FROM product p
               JOIN category c ON c.id = p.category_id
               JOIN stock s ON s.product_id = p.id AND s.quantity >= 20
               LEFT JOIN product_discount d ON d.product_id = p.id
      WHERE p.image_url IS NOT NULL
        AND CHAR_LENGTH(p.name) >= 3) ranked
WHERE rn = 1 OR (rn = 2 AND top_id = 1);

-- shipping_amount 에 순번을 잠시 넣어 주문과 상품을 짝짓고, 아래에서 0 으로 되돌린다
INSERT INTO orders (user_id, status, items_amount, shipping_amount, total_amount, expires_at, paid_at)
SELECT 0, 'PAID', unit_price * (140 - no * 10), no, unit_price * (140 - no * 10), NOW(6), NOW(6) - INTERVAL no HOUR
FROM demo_item;

INSERT INTO order_item (order_id, product_id, product_name, original_price, unit_price, quantity)
SELECT o.id, i.product_id, i.product_name, i.price, i.unit_price, 140 - i.no * 10
FROM demo_item i
         JOIN orders o ON o.user_id = 0 AND o.shipping_amount = i.no;

UPDATE orders SET shipping_amount = 0 WHERE user_id = 0;

COMMIT;

DROP TEMPORARY TABLE demo_item;
