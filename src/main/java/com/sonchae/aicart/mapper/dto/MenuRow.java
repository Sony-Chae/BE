package com.sonchae.aicart.mapper.dto;

import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_menu 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MenuRow {

    private String menuKey;
    private String nameKeywords;
    private String promptVersion;
    private String model;

    public static MenuRow of(String menuKey, String nameKeywords, String promptVersion, String model) {
        return new MenuRow(menuKey, nameKeywords, promptVersion, model);
    }
}
