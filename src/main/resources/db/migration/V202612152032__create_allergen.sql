-- 알레르기 필터용 테이블 3개.
--
-- product.allergy 컬럼만으로는 거를 수 없다 (2026-12-15 덤프 실측, 상품 14,602개):
--   allergy 가 채워진 상품 42% · 비어 있는데 원재료에 새우·우유·땅콩 같은 단어가 있는 상품 4,099개
--   표기가 343가지로 제각각 (대두함유, 조개류(굴), 유당(우유) ...)
--   원재료는 가공 원료 이름으로 적힌다 (우유 → 탈지분유·유청·카제인, 계란 → 난백·난황·전란)
-- 그래서 "무슨 단어를 찾을지" 를 allergen_keyword 로 두고, 상품별 판정 결과를 product_allergen 에 계산해 둔다.

-- 알레르기 기준 목록. id 는 시드에서 수동 부여한다
CREATE TABLE IF NOT EXISTS allergen (
    id    BIGINT      NOT NULL,
    name  VARCHAR(50) NOT NULL COMMENT '대표 이름 (화면 표시용)',
    PRIMARY KEY (id),
    UNIQUE KEY uk_allergen_name (name)
) ENGINE = InnoDB;

-- 알레르기마다 찾을 단어. scope 별로 비교 대상이 다르다
--   USER  : 사용자가 말하는 이름 (달걀, 소고기, 갑각류)        → 사용자 입력을 allergen 으로 바꿀 때
--   LABEL : product.allergy 컬럼에서 찾을 단어 (대두, 쇠고기)   → 표시 기준 판정
--   RAW   : product.raw_materials 에서 찾을 단어 (유청, 난백)  → 원재료 기준 판정
-- 같은 단어가 여러 scope 에 있으면 행도 여러 개다.
-- 키워드를 바꾸면 product_allergen 은 다시 계산해야 한다 (AllergenRecalculateRunner).
CREATE TABLE IF NOT EXISTS allergen_keyword (
    id          BIGINT      NOT NULL AUTO_INCREMENT,
    allergen_id BIGINT      NOT NULL,
    keyword     VARCHAR(50) NOT NULL COMMENT '공백 없이 적는다. 비교할 때 원문 공백도 지운다',
    scope       VARCHAR(10) NOT NULL COMMENT 'USER | LABEL | RAW',
    PRIMARY KEY (id),
    UNIQUE KEY uk_allergen_keyword (allergen_id, keyword, scope),
    KEY idx_allergen_keyword_scope (scope),
    CONSTRAINT fk_allergen_keyword_allergen FOREIGN KEY (allergen_id) REFERENCES allergen (id)
) ENGINE = InnoDB;

-- 상품별 판정 결과 (파생 데이터). 배치가 통째로 지우고 다시 채운다.
-- 근거(source, matched_keyword) 를 남겨 "왜 이 상품이 빠졌나" 를 쿼리로 확인할 수 있게 한다.
-- 표시도 원재료도 걸리면 source 별로 2행이다.
CREATE TABLE IF NOT EXISTS product_allergen (
    product_id      BIGINT      NOT NULL,
    allergen_id     BIGINT      NOT NULL,
    source          VARCHAR(10) NOT NULL COMMENT 'LABEL | RAW — 어느 컬럼에서 걸렸나',
    matched_keyword VARCHAR(50) NOT NULL COMMENT '걸린 단어 (가장 긴 것)',
    PRIMARY KEY (product_id, allergen_id, source),
    KEY idx_product_allergen_allergen (allergen_id, product_id),
    CONSTRAINT fk_product_allergen_product FOREIGN KEY (product_id) REFERENCES product (id),
    CONSTRAINT fk_product_allergen_allergen FOREIGN KEY (allergen_id) REFERENCES allergen (id)
) ENGINE = InnoDB;
