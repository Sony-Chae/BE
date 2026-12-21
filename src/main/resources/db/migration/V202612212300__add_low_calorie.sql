-- "다이어트 중" 조건: 같은 재료의 상품 중 100g당 열량 표시가 낮은 쪽을 고른다 (열량이 둘 다 있을 때만 비교).
-- 초안마다 켜고 끌 수 있고, 새 초안은 회원의 건강 정보 값으로 시작한다.
ALTER TABLE ai_cart_draft
    ADD COLUMN low_calorie BOOLEAN NOT NULL DEFAULT FALSE COMMENT '열량 낮게 (다이어트 중)' AFTER version;

-- 회원의 건강 정보 중 식단 설정 (마이페이지). 행이 없으면 꺼짐. 알레르기는 user_allergen
CREATE TABLE user_diet (
    user_id     BIGINT      NOT NULL,
    low_calorie BOOLEAN     NOT NULL DEFAULT FALSE COMMENT '다이어트 중: AI 장보기가 열량 낮은 상품을 우선한다',
    updated_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (user_id),
    CONSTRAINT fk_user_diet_user FOREIGN KEY (user_id) REFERENCES users (id)
) ENGINE = InnoDB;
