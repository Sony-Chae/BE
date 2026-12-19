package com.sonchae.aicart.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 상품 원재료 글(product.raw_materials) 읽기.
 *
 * <p>원재료는 많이 든 순서로 적고, 하위 원료는 괄호 안에 적는다.
 * <pre>
 * "돼지고기85.39%(국산),정제수,복합시즈닝[소고기,밀,대두],..."
 * "고추장(34.7%)[물엿,고추양념(고춧가루3.3%)],소고기(22.69%국산)"
 * "건고추100%(베트남산50%,중국산50%)"
 * </pre>
 * 괄호 안의 쉼표는 하위 원료·원산지를 나누는 것이라 항목 구분으로 보지 않는다.
 */
public final class RawMaterials {

    private static final Pattern PERCENT = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*%");

    private RawMaterials() {
    }

    /**
     * 맨 앞(가장 많이 든) 원재료의 함량 %. 적혀 있지 않으면 null.
     * [ ] { } 안은 하위 원료의 비율이라 보지 않는다 ("고추장[고춧가루3.3%]" 의 3.3 은 고추장 함량이 아니다).
     */
    public static Double mainIngredientRatio(String rawMaterials) {
        List<String> items = topLevelItems(rawMaterials);
        if (items.isEmpty()) {
            return null;
        }
        Matcher m = PERCENT.matcher(removeSubIngredients(items.getFirst()));
        if (!m.find()) {
            return null;
        }
        double ratio = Double.parseDouble(m.group(1));
        return ratio > 0 && ratio <= 100 ? ratio : null;
    }

    /** 괄호 밖 쉼표로 나눈 항목. 공백은 지운다. "<입력 제외>" 같은 자리표시는 원재료가 없는 것으로 본다 */
    static List<String> topLevelItems(String rawMaterials) {
        List<String> items = new ArrayList<>();
        if (rawMaterials == null) {
            return items;
        }
        String text = rawMaterials.replaceAll("\\s+", "");
        if (text.contains("입력제외")) {
            return items;
        }
        int depth = 0;
        StringBuilder current = new StringBuilder();
        for (char c : text.toCharArray()) {
            switch (c) {
                case '(', '[', '{' -> depth++;
                case ')', ']', '}' -> depth = Math.max(0, depth - 1);
                default -> { }
            }
            if (c == ',' && depth == 0) {
                addIfNotEmpty(items, current);
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        addIfNotEmpty(items, current);
        return items;
    }

    private static void addIfNotEmpty(List<String> items, StringBuilder current) {
        if (!current.isEmpty()) {
            items.add(current.toString());
        }
    }

    private static String removeSubIngredients(String item) {
        StringBuilder out = new StringBuilder();
        int depth = 0;
        for (char c : item.toCharArray()) {
            if (c == '[' || c == '{') {
                depth++;
            } else if (c == ']' || c == '}') {
                depth = Math.max(0, depth - 1);
            } else if (depth == 0) {
                out.append(c);
            }
        }
        return out.toString();
    }
}
