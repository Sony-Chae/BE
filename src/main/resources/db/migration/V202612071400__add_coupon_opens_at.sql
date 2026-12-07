-- 선착순 쿠폰: 발급 시작 시각(opens_at)을 추가한다. 홈 화면에 오픈 시각을 알리고, 그 시각부터 선착순으로 발급한다.
--
-- 쿠폰의 모든 시각(opens_at, expires_at)은 한국 시간(Asia/Seoul)이다.
-- V11 주석의 "expires_at 은 UTC" 는 폐기한다 — 앱의 DB 접속(serverTimezone=Asia/Seoul)과 맞춘다.
-- (V11 파일은 고치지 않는다. 주석만 바꿔도 체크섬이 달라져 이미 적용한 DB 에서 기동이 실패한다)
--
-- 쿠폰 상태(오픈 전·진행 중·소진·만료)는 저장하지 않고 opens_at·expires_at·수량으로 계산한다 (Coupon.status).

ALTER TABLE coupon
    ADD COLUMN opens_at DATETIME(6) NULL COMMENT '발급 시작 시각 (KST)' AFTER issued_quantity;

-- 기존 쿠폰(V1 시드)은 만들어진 시각부터 열려 있던 것으로 본다
UPDATE coupon SET opens_at = created_at WHERE opens_at IS NULL;

ALTER TABLE coupon
    MODIFY COLUMN opens_at   DATETIME(6) NOT NULL COMMENT '발급 시작 시각 (KST)',
    MODIFY COLUMN expires_at DATETIME(6) NULL     COMMENT '만료 시각 (KST). 이 시각부터 발급·사용 불가. NULL 은 V1 시드 쿠폰만',
    ADD CONSTRAINT chk_coupon_period CHECK (expires_at IS NULL OR opens_at < expires_at);
