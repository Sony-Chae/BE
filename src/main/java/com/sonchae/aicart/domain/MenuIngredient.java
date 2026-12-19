package com.sonchae.aicart.domain;

import java.util.List;

/**
 * ① 메뉴 → 재료 결과 한 줄 (ai_menu_ingredient).
 *
 * @param categoryIds  검색할 소분류. 비어도 검색어가 있으면 넓혀서 찾는다
 * @param nameKeywords 상품명 검색어. 비면 소분류 전체 (소분류도 비면 우리가 안 파는 재료)
 * @param features     맞는 상품 이름에 흔한 말 (LLM 에 보낼 후보 정렬)
 * @param excludes     이름에 재료가 있어도 안 맞는 상품을 가리키는 말 (보낼 후보 정렬)
 * @param criteria     이 요리에 맞는 상품 기준. 적합도 판정에 그대로 넘긴다
 * @param optional     취향 재료 (추가 토핑·사리)
 * @param basic        기본 조미료 (소금·설탕·식용유 …). 집에 있을 수 있어 처음엔 담지 않고 사용자가 체크해 더한다
 */
public record MenuIngredient(Long id, String menuName, String ingredient, int seq, List<Long> categoryIds,
                             List<String> nameKeywords, List<String> features, List<String> excludes,
                             String criteria, boolean optional, boolean basic) {

    public static MenuIngredient of(Long id, String menuName, String ingredient, int seq, List<Long> categoryIds,
                                    List<String> nameKeywords, List<String> features, List<String> excludes,
                                    String criteria, boolean optional, boolean basic) {
        return new MenuIngredient(id, menuName, ingredient, seq, categoryIds, nameKeywords, features, excludes, criteria,
                optional, basic);
    }

    /** 찾을 단서(소분류·검색어)가 하나라도 있다. 실제로 있는지는 검색이 정한다 */
    public boolean isSold() {
        return !categoryIds.isEmpty() || !nameKeywords.isEmpty();
    }
}
