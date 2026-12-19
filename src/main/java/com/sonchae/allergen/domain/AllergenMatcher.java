package com.sonchae.allergen.domain;

import com.sonchae.allergen.constants.AllergenKeywordScope;
import com.sonchae.allergen.constants.AllergenSource;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 상품 하나의 표시(allergy)와 원재료(raw_materials)를 키워드에 대 보고 포함된 알레르기를 돌려준다.
 *
 * <p>DB 를 모르는 순수 로직이다 — 배치는 이걸 상품마다 부르기만 한다. 그래서 판정 규칙은 단위 테스트로 고정한다.
 *
 * <p>비교 규칙
 * <ul>
 *   <li>공백을 지우고 부분 문자열로 찾는다 ("탈지 분유" 도 "분유" 에 걸린다).</li>
 *   <li>알레르기·컬럼마다 1건만 남기고, 걸린 키워드 중 가장 긴 것을 근거로 적는다.</li>
 *   <li>빈 값(null·공백)은 아무것도 걸리지 않는다. 표시가 비어 있는 상품을 어떻게 다룰지는 검색 쪽 규칙이다.</li>
 * </ul>
 */
public final class AllergenMatcher {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    /** 알레르기별 키워드. 긴 단어가 앞에 오게 정렬해 첫 매치가 곧 가장 긴 매치가 되게 한다. */
    private final Map<Long, List<String>> labelKeywords;
    private final Map<Long, List<String>> rawKeywords;

    private AllergenMatcher(Map<Long, List<String>> labelKeywords, Map<Long, List<String>> rawKeywords) {
        this.labelKeywords = labelKeywords;
        this.rawKeywords = rawKeywords;
    }

    /** USER 키워드는 상품 판정에 쓰지 않으므로 버린다. */
    public static AllergenMatcher from(List<AllergenKeyword> keywords) {
        return new AllergenMatcher(group(keywords, AllergenKeywordScope.LABEL), group(keywords, AllergenKeywordScope.RAW));
    }

    public List<ProductAllergen> match(Long productId, String allergyLabel, String rawMaterials) {
        List<ProductAllergen> result = new ArrayList<>();
        collect(result, productId, AllergenSource.LABEL, normalize(allergyLabel), labelKeywords);
        collect(result, productId, AllergenSource.RAW, normalize(rawMaterials), rawKeywords);
        return result;
    }

    private static void collect(List<ProductAllergen> result, Long productId, AllergenSource source,
                                String text, Map<Long, List<String>> keywordsByAllergen) {
        if (text.isEmpty()) {
            return;
        }
        keywordsByAllergen.forEach((allergenId, keywords) -> keywords.stream()
                .filter(text::contains)
                .findFirst()
                .ifPresent(keyword -> result.add(ProductAllergen.of(productId, allergenId, source, keyword))));
    }

    private static Map<Long, List<String>> group(List<AllergenKeyword> keywords, AllergenKeywordScope scope) {
        Map<Long, List<String>> grouped = new LinkedHashMap<>();
        keywords.stream()
                .filter(k -> k.getScope() == scope)
                .sorted(Comparator.comparing(AllergenKeyword::getAllergenId))
                .forEach(k -> grouped.computeIfAbsent(k.getAllergenId(), id -> new ArrayList<>()).add(normalize(k.getKeyword())));
        grouped.values().forEach(list -> list.sort(Comparator.comparingInt(String::length).reversed()));
        return grouped;
    }

    static String normalize(String text) {
        return text == null ? "" : WHITESPACE.matcher(text).replaceAll("");
    }
}
