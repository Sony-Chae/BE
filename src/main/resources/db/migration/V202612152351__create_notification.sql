-- 회원이 받은 알림. 실시간 전달(SSE)과 별개로 항상 저장해, 접속해 있지 않던 회원도 나중에 볼 수 있다.
CREATE TABLE notification (
    id          BIGINT       NOT NULL AUTO_INCREMENT,
    user_id     BIGINT       NOT NULL,
    type        VARCHAR(30)  NOT NULL COMMENT 'RESTOCK',
    title       VARCHAR(100) NOT NULL,
    message     VARCHAR(600) NOT NULL,
    target_id   BIGINT       NULL     COMMENT '눌렀을 때 갈 대상. RESTOCK 이면 product.id',
    read_at     DATETIME(6)  NULL     COMMENT 'NULL 이면 안 읽음',
    created_at  DATETIME(6)  NOT NULL,
    PRIMARY KEY (id),
    KEY idx_notification_user (user_id, id)
) ENGINE = InnoDB;
