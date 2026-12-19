-- 알레르기: 표시 의무 여부 + 회원이 저장한 알레르기

-- 알레르기마다 "제품 알레르기 표시에 적을 의무가 있는가".
-- 2028-01-01 시행 4종(참깨·들깨·아몬드·캐슈너트)은 지금 상품 데이터에 의무가 없어 표시에 거의 안 나온다
-- (V202612170249 주석의 실측 참고). 그래서 이 4종은 원재료로만 거르게 되고, 검색 결과에 그 사실을 안내한다.
-- 시행일이 지나 데이터가 바뀌면 이 값만 TRUE 로 바꾼다.
ALTER TABLE allergen
    ADD COLUMN label_required BOOLEAN NOT NULL DEFAULT TRUE COMMENT '표시 의무 대상인가. FALSE 면 원재료로만 거른다';

UPDATE allergen SET label_required = FALSE WHERE id IN (20, 21, 22, 23);

-- 회원이 저장한 알레르기 (온보딩·마이페이지). AI 장바구니가 기본 조건으로 쓴다. 행이 없으면 알레르기 없음.
-- 수정은 PUT /api/users/me/allergens 로 목록을 통째로 바꾼다 (지우고 다시 넣는다).
CREATE TABLE user_allergen (
    user_id     BIGINT      NOT NULL,
    allergen_id BIGINT      NOT NULL,
    created_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id, allergen_id),
    CONSTRAINT fk_user_allergen_allergen FOREIGN KEY (allergen_id) REFERENCES allergen (id)
) ENGINE = InnoDB;
