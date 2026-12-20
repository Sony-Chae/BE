-- 장바구니 상품이 어느 AI 장보기 요리에서 담겼는지. 장바구니 화면이 "채소니가 담은 [요리] 재료" 로 묶어 보여 준다.
-- 직접 담은 상품은 NULL. AI 가 담을 때 이미 있던 상품도 그 요리로 옮긴다 (더하기/바꾸기를 사용자가 고른 뒤라 AI 가 담은 것으로 본다).
-- 초안 메뉴가 지워져도 장바구니 상품은 남기고 묶음만 푼다.
ALTER TABLE cart_item
    ADD COLUMN ai_cart_draft_menu_id BIGINT NULL COMMENT '담아 준 AI 장보기 요리 (ai_cart_draft_menu.id). 직접 담았으면 NULL' AFTER quantity,
    ADD CONSTRAINT fk_cart_item_ai_cart_draft_menu FOREIGN KEY (ai_cart_draft_menu_id) REFERENCES ai_cart_draft_menu (id) ON DELETE SET NULL;
