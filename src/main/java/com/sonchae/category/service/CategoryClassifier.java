package com.sonchae.category.service;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * API 원본 카테고리(prdkind) → 정규화된 소분류 id.
 * 1) 공백과 구분자(· • . , / -)를 지워서 "과·채음료", "과.채음료", "과 · 채음료" 를 같은 문자열로 만든다.
 * 2) 아래 RULES 를 위에서부터 검사해 처음 걸리는 소분류를 사용한다. (순서가 곧 우선순위)
 *    예) "어육소시지" 는 소시지보다 어묵 규칙이 먼저, "김치" 는 김(해조류)보다 김치 규칙이 먼저.
 * 3) 어디에도 안 걸리면 "기타가공품".
 */
@Component
public class CategoryClassifier {

    private static final Pattern SEPARATORS = Pattern.compile("[\\s·•.,/\\-]");
    private static final String FALLBACK = "기타가공품";

    private record Rule(String subCategory, List<String> keywords, List<String> excludes) {
        boolean matches(String normalized) {
            return keywords.stream().anyMatch(normalized::contains)
                    && excludes.stream().noneMatch(normalized::contains);
        }
    }

    private static Rule rule(String subCategory, List<String> keywords) {
        return new Rule(subCategory, keywords, List.of());
    }

    private static Rule rule(String subCategory, List<String> keywords, List<String> excludes) {
        return new Rule(subCategory, keywords, excludes);
    }

    private static final List<Rule> RULES = List.of(
            rule("어묵·맛살", List.of("어묵", "어육", "맛살")),
            rule("김치", List.of("김치", "김칫속", "석박지")),
            rule("아이스크림·빙과", List.of("아이스크림", "아이스밀크", "샤베트", "빙과", "식용얼음")),
            rule("초콜릿·캔디·껌", List.of("초콜릿", "초콜렛", "코코아", "캔디", "켄디", "사탕", "껌", "젤리", "양갱", "캐러멜")),
            rule("견과·땅콩", List.of("견과", "결과류", "땅콩")),
            rule("과자·쿠키", List.of("과자", "비스킷", "쿠키", "크래커", "한과", "강정", "과제")),
            rule("떡", List.of("떡")),
            rule("빵·케이크", List.of("빵", "케이크", "케익", "카스텔라", "도넛", "디저트")),
            rule("커피", List.of("커피", "원두")),
            rule("홍삼·건강식품", List.of("홍삼", "홍상", "인삼", "건강기능", "생식")),
            rule("발효유·요구르트", List.of("발효유", "요구르트", "유산균")),
            rule("치즈", List.of("치즈")),
            rule("우유·분유", List.of("우유", "가공유", "유음료", "산양유", "분유", "연유", "파스퇴라", "유제품")),
            rule("버터·크림", List.of("버터", "크림", "식물성크")),
            rule("계란·알가공", List.of("알가공", "알가열", "열가열성형", "염지란", "난백", "난황", "전란")),
            rule("두유", List.of("두유"), List.of("대두유")),
            rule("차", List.of("침출차", "액상차", "고형차", "홍차", "다류", "차음료")),
            rule("과채음료·주스", List.of("과채음료", "과채주스", "과즙", "주스", "과채가열")),
            rule("주류", List.of("탁주", "소주", "리큐르")),
            rule("탄산·기타음료", List.of("음료", "탄산", "energy")),
            rule("라면", List.of("유탕면", "라면", "용기면")),
            rule("국수·냉면·파스타", List.of("국수", "냉면", "면류", "당면", "파스타", "건면", "숙면", "생면")),
            rule("만두", List.of("만두")),
            rule("국·탕·육수", List.of("식육추출", "추출가공", "추출물가공", "육수")),
            rule("햄·소시지·베이컨", List.of("햄", "소시지", "베이컨")),
            rule("육포·건조육", List.of("건조저장육", "건조저장")),
            rule("정육·포장육", List.of("포장육", "한우", "포장냉동육")),
            rule("양념육·가공육", List.of("양념육", "분쇄가공", "갈비가공", "동그랑땡", "완자", "식육", "즉석육", "순대", "축산물가공", "가육")),
            rule("김·해조류", List.of("김", "해조", "미역"), List.of("튀김")),
            rule("젓갈·액젓", List.of("젓갈", "액젓")),
            rule("수산가공·건어물", List.of("수산", "건어포", "건조포", "오징어")),
            rule("장류", List.of("고추장", "된장", "청국장", "간장", "혼합장", "춘장", "장류")),
            rule("카레·소스·드레싱", List.of("소스", "드레싱", "마요네즈", "케첩", "카레")),
            rule("식용유·참기름", List.of("기름", "유지", "대두유", "카놀라", "올리브", "해바라기유", "현미유", "옥배유", "채종유", "유채유", "야자유", "쇼트닝", "마가린", "향미유", "식용유")),
            rule("잼·설탕·시럽", List.of("잼", "설탕", "당류", "과당", "포도당", "올리고", "물엿", "엿", "덱스트린", "매실농축", "시럽")),
            rule("조미료·소금·식초", List.of("조미", "향신료", "고춧가루", "소금", "천일염", "식초")),
            rule("두부", List.of("두부", "유부")),
            rule("절임·조림·묵", List.of("절임", "조림", "묵", "통조림")),
            rule("즉석·냉동 간편식", List.of("즉석", "즉섭", "튀김", "냉동", "신선편의", "레토르트", "냉장", "비가열", "유탕처리", "유처리")),
            rule("특수의료·환자식", List.of("특수의료", "환자용", "대사질환", "당뇨", "신장질환", "체중조절", "임산")),
            rule("영유아식", List.of("영유아", "조제식", "이유식")),
            rule("밀가루·전분", List.of("밀가루", "전분")),
            rule("곡류·시리얼", List.of("곡류", "곡물", "시리얼", "곡사공")),
            rule("농산가공품", List.of("과채가공", "과채류가공", "과체가공", "서류가공", "두류가공", "농산"))
    );

    private final Map<String, Long> subCategoryIdByName;

    public CategoryClassifier(CategoryMapper categoryMapper) {
        this.subCategoryIdByName = categoryMapper.findAll().stream()
                .filter(c -> c.getDepth() == 2)
                .collect(Collectors.toMap(Category::getName, Category::getId));
        // 규칙에 적힌 소분류 이름이 DB(V2__create_category.sql)에 전부 있는지 시작할 때 검증
        RULES.stream().map(Rule::subCategory).distinct().forEach(this::requireId);
        requireId(FALLBACK);
    }

    public Long classify(String rawCategory) {
        return subCategoryIdByName.get(classifyName(rawCategory));
    }

    static String classifyName(String rawCategory) {
        if (rawCategory == null || rawCategory.isBlank()) {
            return FALLBACK;
        }
        String normalized = SEPARATORS.matcher(rawCategory).replaceAll("").toLowerCase(Locale.ROOT);
        return RULES.stream()
                .filter(r -> r.matches(normalized))
                .map(Rule::subCategory)
                .findFirst()
                .orElse(FALLBACK);
    }

    private void requireId(String name) {
        if (!subCategoryIdByName.containsKey(name)) {
            throw new IllegalStateException("category 테이블에 소분류가 없습니다: " + name);
        }
    }
}
