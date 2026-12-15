-- 받은 쿠폰의 사용 기한. 받은 시각 + 7일 (CouponHistory.create 가 계산해 저장한다).
-- 쿠폰(회차)의 발급 마감(coupon.closes_at)과 따로 둔다: 14시 회차를 받았으면 16시에 회차가 마감돼도 7일 동안 쓸 수 있다.
-- 계산하지 않고 저장하는 이유: 나중에 기한 정책이 바뀌어도 이미 받은 쿠폰의 기한은 그대로여야 한다.

ALTER TABLE coupon_history
    ADD COLUMN expires_at DATETIME(6) NULL COMMENT '사용 기한 (KST). 이 시각부터 주문에 쓸 수 없다' AFTER issued_at;

-- 이미 받은 쿠폰도 받은 시각 + 7일로 채운다
UPDATE coupon_history SET expires_at = issued_at + INTERVAL 7 DAY WHERE expires_at IS NULL;

ALTER TABLE coupon_history
    MODIFY COLUMN expires_at DATETIME(6) NOT NULL COMMENT '사용 기한 (KST). 이 시각부터 주문에 쓸 수 없다';
