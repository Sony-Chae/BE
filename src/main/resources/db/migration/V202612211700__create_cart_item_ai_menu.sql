-- 장바구니 상품을 어느 AI 장보기 요리(들)가 담았는지. 한 상품을 여러 요리가 쓰면 줄이 여러 개다 (장바구니 화면의 "공통" 묶음).
-- 장바구니 상품은 여전히 (user_id, product_id) 한 줄이고, 수량은 더하지 않는다 (2026-12-21 사용자 결정).
-- 직접 담은 상품은 줄이 없다. 장바구니 상품이나 초안 메뉴가 지워지면 같이 지운다.
-- 같은 날 cart_item.ai_cart_draft_menu_id (요리 하나) 로 시작했던 값을 옮긴다. 그 칸은 다음 파일에서 지운다.
CREATE TABLE IF NOT EXISTS cart_item_ai_menu (
    cart_item_id  BIGINT      NOT NULL,
    draft_menu_id BIGINT      NOT NULL COMMENT 'ai_cart_draft_menu.id',
    created_at    DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (cart_item_id, draft_menu_id),
    KEY idx_cart_item_ai_menu_menu (draft_menu_id),
    CONSTRAINT fk_cart_item_ai_menu_item FOREIGN KEY (cart_item_id) REFERENCES cart_item (id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_item_ai_menu_menu FOREIGN KEY (draft_menu_id) REFERENCES ai_cart_draft_menu (id) ON DELETE CASCADE
) ENGINE = InnoDB;

INSERT INTO cart_item_ai_menu (cart_item_id, draft_menu_id)
SELECT id, ai_cart_draft_menu_id FROM cart_item WHERE ai_cart_draft_menu_id IS NOT NULL;
