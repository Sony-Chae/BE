-- 회원: 카카오 단일 소셜 로그인이라 소셜 계정을 별도 테이블로 분리하지 않고 provider/provider_id 를 직접 보관
-- provider = DUMMY 는 loadtest 프로필의 /dev/tokens 가 생성하는 부하 테스트용 계정
CREATE TABLE IF NOT EXISTS users (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    provider           VARCHAR(20)  NOT NULL COMMENT 'KAKAO | DUMMY',
    provider_id        VARCHAR(64)  NOT NULL COMMENT '카카오 회원번호 (DUMMY 는 loadtest-{n})',
    nickname           VARCHAR(50)  NOT NULL,
    email              VARCHAR(255) NULL     COMMENT '카카오 동의 항목이라 미동의 시 NULL',
    profile_image_url  VARCHAR(500) NULL,
    role               VARCHAR(20)  NOT NULL DEFAULT 'USER' COMMENT 'USER | ADMIN',
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_users_provider (provider, provider_id)
) ENGINE = InnoDB;
