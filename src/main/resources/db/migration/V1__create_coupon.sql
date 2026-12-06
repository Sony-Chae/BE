-- 쿠폰(재고) 마스터: total_quantity = 총 재고, issued_quantity = 발급된 수량
CREATE TABLE IF NOT EXISTS coupon (
    id               BIGINT       NOT NULL AUTO_INCREMENT,
    name             VARCHAR(100) NOT NULL,
    total_quantity   INT          NOT NULL,
    issued_quantity  INT          NOT NULL DEFAULT 0,
    created_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at       DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id)
) ENGINE = InnoDB;

-- 발급 이력: (coupon_id, user_id) 유니크로 중복 발급을 DB 레벨에서도 차단
CREATE TABLE IF NOT EXISTS coupon_history (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    coupon_id  BIGINT      NOT NULL,
    user_id    BIGINT      NOT NULL,
    issued_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_coupon_user (coupon_id, user_id)
) ENGINE = InnoDB;

INSERT INTO coupon (name, total_quantity) VALUES ('선착순 10000장 쿠폰', 10000);
