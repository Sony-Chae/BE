-- 20261202_hotrow_fk_toggle.sql 원복: 부하 테스트용으로 추가한 FK 를 제거해 Flyway 기본 스키마 상태로 되돌린다.
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/20261202_hotrow_fk_revert.sql
--
-- FK 를 지워도 FK 가 만든 인덱스(fk 이름과 같은 KEY)는 남는다. 측정에 인덱스 차이까지 없애려면 함께 DROP INDEX 할 것.

ALTER TABLE cart_item
    DROP FOREIGN KEY fk_cart_user,
    DROP FOREIGN KEY fk_cart_product;

ALTER TABLE orders
    DROP FOREIGN KEY fk_orders_user;

ALTER TABLE order_item
    DROP FOREIGN KEY fk_order_item_product;

ALTER TABLE wallet
    DROP FOREIGN KEY fk_wallet_user;

ALTER TABLE wallet_ledger
    DROP FOREIGN KEY fk_ledger_user;

ALTER TABLE wallet_charge
    DROP FOREIGN KEY fk_wallet_charge_user;

ALTER TABLE stock_history
    DROP FOREIGN KEY fk_stock_history_product;
