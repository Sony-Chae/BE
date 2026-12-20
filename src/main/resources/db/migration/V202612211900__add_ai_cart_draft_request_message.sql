-- 초안을 만든 요청 문장 ("부대찌개 2인분, 김치는 집에 있어"). AI 장보기 내역 화면의 제목.
-- 이 칸 전에 만든 초안은 NULL (내역은 메뉴 이름으로 대신 보여 준다).
ALTER TABLE ai_cart_draft
    ADD COLUMN request_message VARCHAR(500) NULL COMMENT '초안을 만든 요청 문장. 내역 화면 제목' AFTER version;
