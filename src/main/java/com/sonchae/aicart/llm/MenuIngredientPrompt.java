package com.sonchae.aicart.llm;

import com.sonchae.aicart.mapper.dto.CategoryExampleRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * ① 메뉴 → 재료 프롬프트와 답 검증. DB·LLM 을 모르는 순수 로직이다.
 *
 * <p>답은 믿지 않고 검사한다: 소분류는 실제 소분류 id 만 남기고, 목록·글자 수는 검색 API 의 제한에 맞춰 자른다.
 * 재료 이름이 비었거나 겹치면 버린다. 남은 재료가 하나도 없으면 빈 목록이다.
 * 소분류가 비어도 검색어가 있으면 단서를 남긴다 — 검색이 넓혀 찾는다 (예전엔 버려서 파는 재료가 "없음" 이 됐다).
 */
public final class MenuIngredientPrompt {

    /** 바꾸면 저장된 ① 결과가 메뉴마다 다시 만들어진다. 측정: docs/ai-cart-measurements.md 6-2-6 (v3).
     * v5 는 기본 조미료(소금·설탕·식용유 …)를 빼지 않고 basic 으로 표시한다.
     * v6 은 마트 사정(생채소 없음)을 알리고, 파는 재료는 검색어를 늘 내게 하고(가공품 이름·짧은 기본형),
     * 메뉴 검색어(같은 음식의 다른 이름·표기)를 더 낸다 — 측정 6-2-18 의 "없는 재료가 엉뚱한 소분류로", "파는 재료인데 검색어 없음" */
    public static final String VERSION = "menu-v6";
    public static final String TEMPLATE = "prompts/ai-cart/menu-ingredients-v6.txt";
    public static final int EXAMPLES_PER_CATEGORY = 4;
    public static final int MAX_TOKENS = 4000;

    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final int MAX_WORDS = 10;
    private static final int MAX_WORD_LENGTH = 30;
    private static final int MAX_INGREDIENT_LENGTH = 100;
    private static final int MAX_CRITERIA_LENGTH = 200;

    private MenuIngredientPrompt() {
    }

    /** 검증을 통과한 ① 답: 메뉴 검색어(같은 음식의 다른 이름·표기)와 재료 */
    public record MenuDraft(List<String> menuKeywords, List<MenuIngredientDraft> ingredients) {
    }

    public static String system(String template, List<CategoryExampleRow> categories) {
        String lines = categories.stream()
                .map(c -> c.getId() + " " + c.getName() + ": " + (c.getExamples() == null ? "" : c.getExamples()))
                .collect(Collectors.joining("\n"));
        return template.replace("{categories}", lines);
    }

    /**
     * @param validCategoryIds 실제 소분류 id
     * @throws GeneralException 답이 JSON 배열이 아닐 때 (_LLM_UNAVAILABLE)
     */
    public static MenuDraft parse(String reply, Collection<Long> validCategoryIds) {
        JsonNode root = readJson(reply);
        if (root.isArray()) { // 메뉴 검색어가 없는 이전 형식 (v5 까지)
            return new MenuDraft(List.of(), parseIngredients(root, validCategoryIds));
        }
        JsonNode ingredients = root.get("ingredients");
        if (ingredients == null || !ingredients.isArray()) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
        }
        return new MenuDraft(words(root.get("menuKeywords")), parseIngredients(ingredients, validCategoryIds));
    }

    /** 기본 조미료 목록 (물 + 소금, 설탕, 후추, 식용유, 간장, 식초, 후추의 다른 이름) */
    private static final List<String> BASIC_SEASONINGS = List.of("소금", "설탕", "후추", "후춧가루", "후추가루", "식용유", "간장", "식초");

    private static List<MenuIngredientDraft> parseIngredients(JsonNode root, Collection<Long> validCategoryIds) {
        Set<Long> valid = Set.copyOf(validCategoryIds);
        Set<String> seen = new LinkedHashSet<>();
        List<MenuIngredientDraft> drafts = new ArrayList<>();
        for (JsonNode node : root) {
            String ingredient = cut(text(node, "ingredient"), MAX_INGREDIENT_LENGTH);
            if (ingredient.isEmpty() || !seen.add(ingredient.replaceAll("\\s+", ""))) {
                continue;
            }
            List<Long> categoryIds = new ArrayList<>(new LinkedHashSet<>(longs(node.get("categoryIds")).stream()
                    .filter(valid::contains).toList()));
            List<String> keywords = words(node.get("nameKeywords"));
            boolean sold = !categoryIds.isEmpty() || !keywords.isEmpty(); // 찾을 단서가 하나라도 있으면 검색한다
            drafts.add(new MenuIngredientDraft(ingredient, categoryIds, keywords,
                    sold ? words(node.get("features")) : List.of(),
                    sold ? words(node.get("excludes")) : List.of(),
                    sold ? emptyToNull(cut(text(node, "criteria"), MAX_CRITERIA_LENGTH)) : null,
                    node.path("optional").asBoolean(false),
                    node.path("basic").asBoolean(false) && isBasicSeasoning(ingredient)));
        }
        return drafts;
    }

    /**
     * 기본 조미료가 될 수 있는 재료인가 (사람이 정한 목록, 2026-12-19). LLM 이 basic 이라고 해도 목록 밖이면 필수로 둔다.
     * 목록 안이어도 그 요리의 맛을 정하는 양념(불고기의 간장)은 LLM 이 basic 아님으로 답하니 그 답을 따른다.
     * 이름 끝이 목록과 같으면 같은 것으로 본다 (국간장, 사과식초, 꽃소금). 물만 이름이 같아야 한다 (콩나물). 물은 재료로 뽑지
     * 않지만 (프롬프트) 적어 오면 기본으로 본다.
     */
    static boolean isBasicSeasoning(String ingredient) {
        String name = ingredient.replaceAll("\\s+", "");
        return name.equals("물") || BASIC_SEASONINGS.stream().anyMatch(name::endsWith);
    }

    /** 설명이 섞여도 처음 나온 JSON 객체({...}) 또는 배열([...]) 만 읽는다 */
    private static JsonNode readJson(String reply) {
        int object = reply.indexOf('{');
        int array = reply.indexOf('[');
        boolean isObject = object >= 0 && (array < 0 || object < array);
        int start = isObject ? object : array;
        int end = reply.lastIndexOf(isObject ? '}' : ']');
        if (start < 0 || end < start) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
        }
        try {
            JsonNode root = JSON.readTree(reply.substring(start, end + 1));
            if (!root.isArray() && !root.isObject()) {
                throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
            }
            return root;
        } catch (JacksonException e) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE, e);
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.get(field);
        return v == null || !v.isString() ? "" : v.asString().strip();
    }

    private static List<Long> longs(JsonNode array) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        List<Long> out = new ArrayList<>();
        for (JsonNode v : array) {
            if (v.isIntegralNumber()) {
                out.add(v.asLong());
            } else if (v.isString() && v.asString().strip().matches("\\d{1,9}")) { // "302" 처럼 문자열로 줄 때가 있다
                out.add(Long.parseLong(v.asString().strip()));
            }
        }
        return out;
    }

    private static List<String> words(JsonNode array) {
        if (array == null || !array.isArray()) {
            return List.of();
        }
        LinkedHashSet<String> out = new LinkedHashSet<>();
        for (JsonNode v : array) {
            if (v.isString()) {
                String w = v.asString().strip();
                if (!w.isEmpty() && w.length() <= MAX_WORD_LENGTH) {
                    out.add(w);
                }
            }
        }
        return out.stream().limit(MAX_WORDS).toList();
    }

    private static String cut(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String emptyToNull(String s) {
        return s.isEmpty() ? null : s;
    }
}
