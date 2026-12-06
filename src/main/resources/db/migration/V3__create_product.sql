-- 상품: HACCP 제품정보 API(B553748/CertImgListServiceV3) 적재 + 가격은 생성값 (재고는 V5__create_stock.sql)
CREATE TABLE IF NOT EXISTS product (
    id              BIGINT       NOT NULL AUTO_INCREMENT,
    report_no       VARCHAR(30)  NOT NULL COMMENT 'prdlstReportNo (품목보고번호)',
    name            VARCHAR(500) NOT NULL COMMENT 'prdlstNm',
    category_id     BIGINT                COMMENT '정규화된 소분류 (category.depth = 2)',
    raw_category    VARCHAR(255)          COMMENT 'API 원본 prdkind (유형명)',
    product_gb      VARCHAR(50)           COMMENT 'productGb (식품/축산물)',
    manufacturer    VARCHAR(1000),
    seller          VARCHAR(1000),
    capacity        VARCHAR(1000),
    allergy         VARCHAR(1000),
    raw_materials   TEXT,
    nutrient        TEXT,
    image_url       VARCHAR(1000)         COMMENT 'imgurl1',
    meta_image_url  VARCHAR(1000)         COMMENT 'imgurl2',
    price           INT          NOT NULL COMMENT '생성값 (PricePolicy)',
    created_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at      DATETIME(6)  NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_product_report_no (report_no),
    KEY idx_product_category (category_id),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES category (id)
) ENGINE = InnoDB;
