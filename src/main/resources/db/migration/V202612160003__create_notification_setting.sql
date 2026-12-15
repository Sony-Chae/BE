-- 회원의 알림 켜기·끄기. 행이 없으면 켜짐이다 (한 번도 바꾸지 않은 회원은 행을 만들지 않는다).
CREATE TABLE notification_setting (
    user_id     BIGINT      NOT NULL,
    enabled     BOOLEAN     NOT NULL,
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id)
) ENGINE = InnoDB;
