-- 20261215_best_seller_demo.sql 원복: 시연용 주문(user_id = 0)만 지운다.
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/20261215_best_seller_demo_revert.sql

DELETE oi FROM order_item oi JOIN orders o ON o.id = oi.order_id WHERE o.user_id = 0;
DELETE FROM orders WHERE user_id = 0;
