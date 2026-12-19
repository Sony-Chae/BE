-- AI 장바구니 초안 (docs/ai-cart-design.md "칸 채우기"). 대화 하나 = 초안 하나. 실제 장바구니(cart_item)와 분리한다.
-- 진실은 입력 (칸 상태, 이 대화의 알레르기, 고정한 상품) 이다. 결과 (담긴 상품) 도 저장해 보고 있는 장바구니가
-- 몰래 바뀌지 않게 하고, 조건이 바뀔 때만 다시 계산한다.
--
-- 칸은 초안이 복사해 들고 있다 (ai_cart_draft_slot.ingredient). ai_menu_ingredient 는 프롬프트 버전이 바뀌면
-- 지우고 새 id 로 다시 만드는 파생 데이터라, 그 id 에 FK 를 걸면 초안 칸이 같이 지워지거나 지우기가 막힌다.

-- 초안
CREATE TABLE IF NOT EXISTS ai_cart_draft (
    id         BIGINT      NOT NULL AUTO_INCREMENT,
    user_id    BIGINT      NOT NULL,
    status     VARCHAR(20) NOT NULL COMMENT 'PREPARING (처음 계산 중: 처음 보는 메뉴면 백그라운드) | DRAFTING (작성 중) | FAILED (준비 실패) | COMMITTED (장바구니에 담음) | ABANDONED',
    version    BIGINT      NOT NULL DEFAULT 0 COMMENT '동시에 두 요청이 고칠 때 확인용 (낙관적 락)',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_ai_cart_draft_user_status (user_id, status),
    KEY idx_ai_cart_draft_status_updated (status, updated_at) COMMENT '버려진 초안 정리',
    CONSTRAINT fk_ai_cart_draft_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB;

-- 이 대화의 알레르기. 초안을 만들 때 user_allergen 을 복사한다. 행이 없으면 알레르기 없음
CREATE TABLE IF NOT EXISTS ai_cart_draft_allergen (
    draft_id    BIGINT NOT NULL,
    allergen_id BIGINT NOT NULL,
    PRIMARY KEY (draft_id, allergen_id),
    CONSTRAINT fk_ai_cart_draft_allergen_draft FOREIGN KEY (draft_id) REFERENCES ai_cart_draft (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_cart_draft_allergen_allergen FOREIGN KEY (allergen_id) REFERENCES allergen (id)
) ENGINE = InnoDB;

-- 초안 안의 메뉴
CREATE TABLE IF NOT EXISTS ai_cart_draft_menu (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    draft_id           BIGINT       NOT NULL,
    menu_key           VARCHAR(100) NOT NULL COMMENT 'ai_menu_ingredient.menu_key 와 같다',
    menu_name          VARCHAR(100) NOT NULL,
    ready_meal_allowed TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '"직접 할거야" 면 0 (완제품을 후보에서 뺀다)',
    created_at         DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_cart_draft_menu (draft_id, menu_key),
    CONSTRAINT fk_ai_cart_draft_menu_draft FOREIGN KEY (draft_id) REFERENCES ai_cart_draft (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- 칸과 사용자 조건 (입력)
CREATE TABLE IF NOT EXISTS ai_cart_draft_slot (
    id                 BIGINT       NOT NULL AUTO_INCREMENT,
    draft_menu_id      BIGINT       NOT NULL,
    menu_ingredient_id BIGINT       NULL     COMMENT '복사해 온 ai_menu_ingredient.id. FK 없음 (프롬프트 버전이 바뀌면 사라진다)',
    ingredient         VARCHAR(100) NOT NULL,
    seq                INT          NOT NULL COMMENT '화면 순서',
    optional           TINYINT(1)   NOT NULL COMMENT '취향 재료 (처음 state 는 OFF)',
    basic              TINYINT(1)   NOT NULL COMMENT '기본 조미료 (처음 state 는 OFF)',
    state              VARCHAR(20)  NOT NULL COMMENT '덮을 대상: AUTO (서버가 채움) | DIY (직접: 단일 재료만). 아님: PINNED (사용자가 고른 상품) | HOME (집에 있음) | OFF (안 담음: 취향·기본 조미료의 처음 상태, "빼줘")',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_cart_draft_slot (draft_menu_id, ingredient),
    CONSTRAINT fk_ai_cart_draft_slot_menu FOREIGN KEY (draft_menu_id) REFERENCES ai_cart_draft_menu (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- 담긴 상품 (결과). 칸 채우기 DP 가 고른 것 + 사용자가 고정한 것
CREATE TABLE IF NOT EXISTS ai_cart_draft_item (
    id            BIGINT      NOT NULL AUTO_INCREMENT,
    draft_menu_id BIGINT      NOT NULL,
    product_id    BIGINT      NOT NULL,
    quantity      INT         NOT NULL DEFAULT 1,
    kind          VARCHAR(20) NOT NULL COMMENT 'READY_MEAL | PARTIAL | SINGLE',
    pinned        TINYINT(1)  NOT NULL DEFAULT 0 COMMENT '사용자가 고정. 다시 계산해도 바뀌지 않는다',
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_cart_draft_item (draft_menu_id, product_id),
    KEY idx_ai_cart_draft_item_product (product_id),
    CONSTRAINT fk_ai_cart_draft_item_menu FOREIGN KEY (draft_menu_id) REFERENCES ai_cart_draft_menu (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_cart_draft_item_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT chk_ai_cart_draft_item_quantity CHECK (quantity > 0)
) ENGINE = InnoDB;

-- 담긴 상품이 덮는 칸. 상품끼리 칸이 겹칠 수 있어 칸당 하나로 제한하지 않는다
CREATE TABLE IF NOT EXISTS ai_cart_draft_item_slot (
    draft_item_id BIGINT NOT NULL,
    draft_slot_id BIGINT NOT NULL,
    PRIMARY KEY (draft_item_id, draft_slot_id),
    KEY idx_ai_cart_draft_item_slot_slot (draft_slot_id),
    CONSTRAINT fk_ai_cart_draft_item_slot_item FOREIGN KEY (draft_item_id) REFERENCES ai_cart_draft_item (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_cart_draft_item_slot_slot FOREIGN KEY (draft_slot_id) REFERENCES ai_cart_draft_slot (id) ON DELETE CASCADE
) ENGINE = InnoDB;
