-- 재입고 알림 신청. 1회용이라 알림을 만들면 행을 지운다 (다시 품절되면 새로 신청).
-- 유니크 키가 중복 신청을 막고, product_id 로 시작해 입고 때 신청자를 찾는 데도 쓰인다.
-- users·product 참조는 다른 테이블과 같이 논리적 FK 로 둔다.
CREATE TABLE restock_subscription (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    product_id  BIGINT      NOT NULL,
    user_id     BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_restock_subscription (product_id, user_id)
) ENGINE = InnoDB;
