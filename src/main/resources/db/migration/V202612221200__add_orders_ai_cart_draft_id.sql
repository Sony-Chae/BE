-- 주문이 어느 AI 장바구니(초안)에서 나왔는지 남긴다. 장바구니·바로구매로 만든 주문은 NULL.
-- 초안이 "결제된 것"인지는 이 칸 + status = 'PAID' 로 판정한다 (초안에 상태를 따로 두지 않는다 — 주문이 진실).
-- 초안을 지워도(버림) 행은 남지만, 행이 실제로 지워지면 주문은 남기고 연결만 끊는다.
ALTER TABLE orders
    ADD COLUMN ai_cart_draft_id BIGINT NULL COMMENT '이 주문을 만든 AI 장바구니 초안. 아니면 NULL' AFTER user_id,
    ADD KEY idx_orders_ai_cart_draft (ai_cart_draft_id, status),
    ADD CONSTRAINT fk_orders_ai_cart_draft FOREIGN KEY (ai_cart_draft_id) REFERENCES ai_cart_draft (id) ON DELETE SET NULL;
