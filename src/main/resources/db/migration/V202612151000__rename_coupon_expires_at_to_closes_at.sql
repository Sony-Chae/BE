-- 쿠폰의 expires_at 은 이제 "발급 마감" 만 뜻한다. 이름을 closes_at 으로 바꾼다.
-- 받은 쿠폰의 사용 기한은 발급분마다 따로 둔다 (coupon_history.expires_at, 다음 마이그레이션).
--
-- 하루 4회차(12·14·16·20시) 선착순: 각 회차는 다음 회차가 열릴 때 마감되고, 20시 회차는 자정에 마감된다.
--
-- MySQL 은 CHECK 제약이 쓰는 컬럼의 이름 변경을 거부한다 (ERROR 3959). chk_coupon_period 를 지우고 바꾼 뒤 다시 만든다.

ALTER TABLE coupon DROP CHECK chk_coupon_period;

ALTER TABLE coupon
    CHANGE COLUMN expires_at closes_at DATETIME(6) NULL
        COMMENT '발급 마감 시각 (KST). 이 시각부터 발급 불가. NULL 은 V1 시드 쿠폰만';

ALTER TABLE coupon
    ADD CONSTRAINT chk_coupon_period CHECK (closes_at IS NULL OR opens_at < closes_at);
