package com.sonchae.aicart.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_menu_ingredient 한 줄. 목록 칸은 JSON 문자열 그대로 ({@link com.sonchae.aicart.service.AiCartResultStore} 가 바꾼다) */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MenuIngredientRow {
    private Long id;
    private String menuKey;
    private String menuName;
    private String ingredient;
    private Integer seq;
    private String categoryIds;
    private String nameKeywords;
    private String features;
    private String excludes;
    private String criteria;
    private Boolean optional;
    private Boolean basic;
    private String promptVersion;
    private String model;

    public static MenuIngredientRow forInsert(String menuKey, String menuName, String ingredient, int seq,
                                              String categoryIds, String nameKeywords, String features, String excludes,
                                              String criteria, boolean optional, boolean basic, String promptVersion,
                                              String model) {
        return new MenuIngredientRow(null, menuKey, menuName, ingredient, seq, categoryIds, nameKeywords, features,
                excludes, criteria, optional, basic, promptVersion, model);
    }
}
