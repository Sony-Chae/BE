package com.sonchae.category.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CategoryClassifierTest {

    @ParameterizedTest
    @CsvSource({
            "과자, 과자·쿠키",
            "과자(스낵과자류), 과자·쿠키",
            "과·채음료, 과채음료·주스",
            "과 · 채음료, 과채음료·주스",
            "'과,채주스', 과채음료·주스",
            "어육소시지, 어묵·맛살",          // 소시지보다 어묵 우선
            "소시지, 햄·소시지·베이컨",
            "밀크초콜릿, 초콜릿·캔디·껌",     // 우유보다 초콜릿 우선
            "배추김치, 김치",                 // 김(해조류)보다 김치 우선
            "조미김, 김·해조류",
            "튀김식품, 즉석·냉동 간편식",     // '김'이 들어가지만 해조류 아님
            "포장육, 정육·포장육",            // '장'이 들어가지만 장류 아님
            "고추장, 장류",
            "콩기름(대두유), 식용유·참기름",   // 두유 아님
            "체중조절용 조제식품, 특수의료·환자식",
            "성장기용 조제식, 영유아식",
            "유탕면류(용기면), 라면",
            "Energy Drinks, 탄산·기타음료",
            "기타가공품, 기타가공품",
    })
    void 원본_카테고리를_소분류로_매핑(String raw, String expected) {
        assertThat(CategoryClassifier.classifyName(raw)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource(value = {"NULL", "''", "'   '"}, nullValues = "NULL")
    void 비어있으면_기타(String raw) {
        assertThat(CategoryClassifier.classifyName(raw)).isEqualTo("기타가공품");
    }
}
