-- AI 장바구니 LLM 결과 저장. 같은 질문에 다시 돈·시간을 쓰지 않고, 같은 메뉴는 늘 같은 답을 주려고 둔다
-- (같은 프롬프트도 실행마다 재료·검색어가 달라진다. docs/ai-cart-measurements.md 6-2-6).
-- 모두 파생 데이터다. 그 표의 프롬프트 버전이 바뀌면 지우고 다시 만든다.
--
-- 흐름: ① 메뉴 → 재료 (ai_menu, ai_menu_ingredient)
--       ② 재료 → 맞는 상품 (ai_fit_judgement)
--       메뉴 이름으로 찾은 상품이 이 메뉴인가 (ai_menu_fit) → 맞음·애매만 재료를 대신하나 (ai_substitute)

-- ① 메뉴 한 줄. 상품명에서 이 메뉴를 찾을 말 (같은 음식의 다른 이름·표기: 카레라이스 → 카레·커리).
-- 대신할 상품을 메뉴 이름으로 찾았는데 대신하는 상품이 하나도 없을 때 한 번 넓혀 찾는 데 쓴다 (측정 6-2-15).
-- 재료(ai_menu_ingredient)와 같이 만들어진다.
CREATE TABLE IF NOT EXISTS ai_menu (
    menu_key       VARCHAR(100) NOT NULL COMMENT '공백을 지운 메뉴 이름 (부대 찌개 = 부대찌개)',
    name_keywords  JSON         NOT NULL COMMENT '상품명 검색어. 비면 메뉴 이름으로만 찾는다',
    prompt_version VARCHAR(20)  NOT NULL,
    model          VARCHAR(50)  NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (menu_key)
) ENGINE = InnoDB;

-- ① 메뉴 → 재료. (메뉴, 재료) 한 줄. 메뉴마다 처음 요청 때 LLM 을 한 번 불러 채운다
CREATE TABLE IF NOT EXISTS ai_menu_ingredient (
    id             BIGINT       NOT NULL AUTO_INCREMENT,
    menu_key       VARCHAR(100) NOT NULL COMMENT '공백을 지운 메뉴 이름 (부대 찌개 = 부대찌개)',
    menu_name      VARCHAR(100) NOT NULL COMMENT '처음 요청한 그대로',
    ingredient     VARCHAR(100) NOT NULL,
    seq            INT          NOT NULL COMMENT 'LLM 이 낸 순서 (화면 순서)',
    category_ids   JSON         NOT NULL COMMENT '검색할 소분류. 빈 배열이면 우리가 안 파는 재료',
    name_keywords  JSON         NOT NULL COMMENT '상품명 검색어. 빈 배열이면 소분류 전체',
    features       JSON         NOT NULL COMMENT '맞는 상품 이름에 흔한 말. LLM 에 보낼 후보 정렬에 쓴다',
    excludes       JSON         NOT NULL COMMENT '이름에 재료가 있어도 안 맞는 상품을 가리키는 말. 보낼 후보 정렬에 쓴다',
    criteria       VARCHAR(200) NULL     COMMENT '이 요리에 맞는 상품 기준 한 문장. 적합도 판정에 그대로 넘긴다',
    optional       TINYINT(1)   NOT NULL COMMENT '취향 재료 (추가 토핑·사리)',
    basic          TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '기본 조미료 (소금·설탕·식용유 …). 집에 있을 수 있어 처음엔 담지 않는다',
    prompt_version VARCHAR(20)  NOT NULL,
    model          VARCHAR(50)  NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_ai_menu_ingredient (menu_key, ingredient)
) ENGINE = InnoDB;

-- ② 적합도 판정: 이 상품이 이 재료 자체로 맞나. (메뉴 재료, 상품) 한 줄.
-- 안 맞음(NO_MATCH)도 저장해야 "이미 물어본 상품" 을 알고 다시 묻지 않는다
CREATE TABLE IF NOT EXISTS ai_fit_judgement (
    menu_ingredient_id BIGINT      NOT NULL,
    product_id         BIGINT      NOT NULL,
    grade              VARCHAR(20) NOT NULL COMMENT 'REPRESENTATIVE | MATCH | AMBIGUOUS | NO_MATCH',
    prompt_version     VARCHAR(20) NOT NULL,
    model              VARCHAR(50) NOT NULL,
    created_at         DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (menu_ingredient_id, product_id),
    KEY idx_ai_fit_judgement_product (product_id),
    CONSTRAINT fk_ai_fit_judgement_menu_ingredient FOREIGN KEY (menu_ingredient_id) REFERENCES ai_menu_ingredient (id) ON DELETE CASCADE,
    CONSTRAINT fk_ai_fit_judgement_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- 메뉴 적합 확인: 이 상품을 쓰면 결과가 이 메뉴가 되나. (메뉴, 상품) 한 줄. 재료가 아니라 메뉴를 본다 (ai_fit_judgement 와 다른 질문).
-- 다른 음식(크림 토마토 소스, 카레볶음밥)을 여기서 걸러 대신할 상품 판정에 보내지 않는다.
-- 재료 목록과 상관없는 판정이라 재료가 다시 만들어져도 지우지 않는다. 아님도 저장해 다시 묻지 않는다
CREATE TABLE IF NOT EXISTS ai_menu_fit (
    menu_key       VARCHAR(100) NOT NULL COMMENT 'ai_menu.menu_key 와 같다',
    product_id     BIGINT       NOT NULL,
    fit            VARCHAR(20)  NOT NULL COMMENT 'MATCH 맞음 (그 메뉴. 완제품·양념·재료 그 자체) | AMBIGUOUS 애매 (포함되지만 완전히 같은 요리인지 애매) | NO_MATCH 아님 (다른 요리·이름만 겹침)',
    original_dish  VARCHAR(100) NULL     COMMENT '상품이 원래 무슨 요리용인지. LLM 이 판정하며 먼저 적는다 (인도 마크니 카레). 애매 상품을 담았을 때 안내에 쓴다',
    prompt_version VARCHAR(20)  NOT NULL,
    model          VARCHAR(50)  NOT NULL,
    created_at     DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (menu_key, product_id),
    KEY idx_ai_menu_fit_product (product_id),
    CONSTRAINT fk_ai_menu_fit_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
) ENGINE = InnoDB;

-- 대신할 상품 판정. (메뉴, 상품) 한 줄. 메뉴에 맞는 상품이 그 요리의 재료 칸 여러 개를 대신하는지
-- (된장찌개양념 → 된장·마늘, 비비고 된장찌개 → 전부). 대신 안 함(NONE)도 저장해 다시 묻지 않는다.
-- ai_fit_judgement 와 따로 두는 이유: 같은 (재료 칸, 상품) 쌍이 "이 재료 자체인가"(②)와 "품고 대신하나"에
-- 각각 다른 답을 가진다. 재료 목록에 기대므로 그 메뉴의 재료가 다시 만들어지면 지운다.
CREATE TABLE IF NOT EXISTS ai_substitute (
    menu_key        VARCHAR(100) NOT NULL COMMENT 'ai_menu.menu_key 와 같다',
    product_id      BIGINT       NOT NULL,
    kind            VARCHAR(20)  NOT NULL COMMENT 'READY_MEAL | PARTIAL | NONE',
    covers          JSON         NOT NULL COMMENT '대신함: 따로 사지 않아도 되는 ai_menu_ingredient.id. NONE 은 빈 배열',
    contained_covers JSON         NOT NULL DEFAULT (JSON_ARRAY()) COMMENT '들어 있음: 상품에 들어 있지만 따로 넣으면 더 채워지는 ai_menu_ingredient.id. 장바구니에 남기고 "빼도 됨" 으로 보인다',
    prompt_version  VARCHAR(20)  NOT NULL,
    model           VARCHAR(50)  NOT NULL,
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (menu_key, product_id),
    KEY idx_ai_substitute_product (product_id),
    CONSTRAINT fk_ai_substitute_product FOREIGN KEY (product_id) REFERENCES product (id) ON DELETE CASCADE
) ENGINE = InnoDB;
