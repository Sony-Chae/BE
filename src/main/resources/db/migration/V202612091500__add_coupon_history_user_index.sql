-- 내 쿠폰 목록 (GET /api/users/me/coupons): user_id 로 찾아 id 최신순으로 커서 페이징한다.
-- 기존 uk_coupon_user (coupon_id, user_id) 는 coupon_id 가 앞이라 회원 기준 조회에 못 쓴다.
CREATE INDEX idx_coupon_history_user ON coupon_history (user_id, id);
