-- 회원 탈퇴 시각. NULL 이면 이용 중인 회원.
-- 주문·결제·잔액 원장이 user_id 를 가리키므로 행은 지우지 않고, 개인정보(카카오 회원번호·닉네임·이메일·사진)만 비운다.
-- provider_id 는 withdrawn-{id} 로 바꿔 uk_users_provider 를 비켜 준다 (같은 카카오 계정으로 다시 로그인하면 새 회원이 된다).
ALTER TABLE users
    ADD COLUMN withdrawn_at DATETIME(6) NULL COMMENT '탈퇴 시각. 이용 중이면 NULL' AFTER role;
