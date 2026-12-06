-- 부하 테스트 비교용: users·product 참조 FK 를 추가한다 (04단계 "FK 유무 비교" 실험)
--
-- 기본 스키마(Flyway db/migration)에는 이 FK 들이 없다. 핫 로우에 공유 락이 걸려 측정에 섞이기 때문이다.
-- Flyway 버전에 넣지 않는 이유: 실험이 끝나면 되돌려야 하는 일시적 변경이라 이력에 남기면 안 된다.
-- 이 스크립트는 "FK 가 있을 때" 쪽 수치를 재기 위해 일시적으로 추가하는 용도다.
--
-- 실행:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/20261202_hotrow_fk_toggle.sql
-- 원복:  docker compose exec -T mysql mysql -usonchae -psonchae sonchae < docker/mysql/experiment/20261202_hotrow_fk_revert.sql
--
-- 주의: 기존 데이터에 고아 행이 있으면 ADD CONSTRAINT 가 실패한다.
--       먼저 고아 행 검증 쿼리(노션 9장)로 0행을 확인할 것.

ALTER TABLE cart_item
    ADD CONSTRAINT fk_cart_user    FOREIGN KEY (user_id)    REFERENCES users (id),
    ADD CONSTRAINT fk_cart_product FOREIGN KEY (product_id) REFERENCES product (id);

ALTER TABLE orders
    ADD CONSTRAINT fk_orders_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE order_item
    ADD CONSTRAINT fk_order_item_product FOREIGN KEY (product_id) REFERENCES product (id);

ALTER TABLE wallet
    ADD CONSTRAINT fk_wallet_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE wallet_ledger
    ADD CONSTRAINT fk_ledger_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE wallet_charge
    ADD CONSTRAINT fk_wallet_charge_user FOREIGN KEY (user_id) REFERENCES users (id);

ALTER TABLE stock_history
    ADD CONSTRAINT fk_stock_history_product FOREIGN KEY (product_id) REFERENCES product (id);
