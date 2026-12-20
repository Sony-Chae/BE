-- 요리 하나만 담던 칸. cart_item_ai_menu (요리 여러 개) 로 옮겼다 (V202612211700).
ALTER TABLE cart_item
    DROP FOREIGN KEY fk_cart_item_ai_cart_draft_menu,
    DROP COLUMN ai_cart_draft_menu_id;
