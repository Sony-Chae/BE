package com.sonchae.aicart.llm;

import com.sonchae.allergen.constants.AllergenKeywordScope;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenKeyword;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import tools.jackson.databind.JsonNode;

/**
 * 사용자 말 해석 프롬프트와 답 검증. 사용자 말에서 만들 요리와 못 먹는 재료 이름만 뽑는다.
 *
 * <p>LLM 은 이름을 뽑기만 한다. 23종으로 바꾸고 못 바꾼 말을 "걸러낼 수 없음" 으로 돌리는 건 코드
 * ({@link com.sonchae.allergen.domain.AllergenDictionary}) 가 한다. 묶음 이름(견과류 등)도 LLM 이 펼치지 않는다.
 */
public final class RequestInterpretationPrompt {

    /** 측정: docs/ai-cart-measurements.md (사용자 말 해석) */
    public static final String VERSION = "interpret-v1";
    public static final String TEMPLATE = "prompts/ai-cart/request-interpretation-v1.txt";
    public static final int MAX_TOKENS = 300;
    /** 요청마다 부르는 호출이라 싼 모델. 시험 문장 40개에서 알레르기 놓침 0, 정확 일치 35/36 (측정 6-2-43) */
    public static final String MODEL = "claude-haiku-5-5";

    private static final int MAX_MENUS = 5;
    private static final int MAX_MENU_LENGTH = 50;
    private static final int MAX_ALLERGIES = 10;
    private static final int MAX_ALLERGY_LENGTH = 30;

    private RequestInterpretationPrompt() {
    }

    /** 23종마다 "이름: 같은 뜻으로 받는 말" 한 줄 */
    public static String system(String template, List<Allergen> allergens, List<AllergenKeyword> keywords) {
        Map<Long, List<String>> userWords = keywords.stream()
                .filter(k -> k.getScope() == AllergenKeywordScope.USER)
                .collect(Collectors.groupingBy(AllergenKeyword::getAllergenId,
                        Collectors.mapping(AllergenKeyword::getKeyword, Collectors.toList())));
        String lines = allergens.stream()
                .map(a -> a.getName() + ": " + userWords.getOrDefault(a.getId(), List.of()).stream()
                        .filter(w -> !w.equals(a.getName()))
                        .collect(Collectors.joining(", ")))
                .collect(Collectors.joining("\n"));
        return template.replace("{allergens}", lines);
    }

    /** @throws GeneralException 답에 JSON 객체가 없을 때 (_LLM_UNAVAILABLE) */
    public static RequestInterpretationDraft parse(String reply) {
        JsonNode root = LlmJson.readObject(reply);
        return new RequestInterpretationDraft(
                strings(root.get("menus"), MAX_MENUS, MAX_MENU_LENGTH),
                strings(root.get("allergies"), MAX_ALLERGIES, MAX_ALLERGY_LENGTH));
    }

    /** 빈 값·너무 긴 값은 버리고, 공백만 다른 중복은 하나로 */
    private static List<String> strings(JsonNode array, int maxCount, int maxLength) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        LinkedHashSet<String> seen = new LinkedHashSet<>();
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (JsonNode v : array) {
            if (!v.isString()) {
                continue;
            }
            String s = v.asString().strip();
            if (!s.isEmpty() && s.length() <= maxLength && seen.add(s.replaceAll("\\s+", ""))) {
                out.add(s);
            }
        }
        return out.stream().limit(maxCount).toList();
    }
}
