-- 매일 회차 쿠폰이 두 번 만들어지지 않게 막는다 (스케줄러가 앱 시작 때와 자정에 돌고, 서버가 여러 대일 수 있다).
-- 회차 = (오픈 시각, 대상 카테고리). 카테고리 배정은 날짜로 정해지므로 다시 돌려도 같은 값이 나와 이 키에 걸린다.
-- 관리자 쿠폰(category_id NULL)은 MySQL UNIQUE 가 NULL 중복을 허용하므로 같은 시각에 여러 개 만들 수 있다.

ALTER TABLE coupon
    ADD UNIQUE KEY uk_coupon_opens_category (opens_at, category_id);
