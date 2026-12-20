-- 이 대화에서 사용자가 "알레르기 표시가 없지만 직접 확인했다" 고 고른 상품 (장바구니의 [재료 직접 고르기]).
-- 이 상품은 판정이 "확인 필요" 여도 쓸 수 있는 것으로 본다. 알레르기가 들어 있다고 판정되면(표시·원재료) 여전히 뺀다.
-- 이 대화의 알레르기를 바꾸면 비운다 (확인은 그때의 알레르기 기준이라).
CREATE TABLE IF NOT EXISTS ai_cart_draft_confirmed_product (
    draft_id   BIGINT      NOT NULL,
    product_id BIGINT      NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (draft_id, product_id),
    CONSTRAINT fk_ai_cart_draft_confirmed_draft FOREIGN KEY (draft_id) REFERENCES ai_cart_draft (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_cart_draft_confirmed_product FOREIGN KEY (product_id) REFERENCES product (id)
) ENGINE = InnoDB;
