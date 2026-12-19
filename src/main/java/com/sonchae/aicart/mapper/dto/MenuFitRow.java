package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.domain.MenuFitJudgement;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_menu_fit 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class MenuFitRow {
    private String menuKey;
    private Long productId;
    private MenuFit fit;
    private String originalDish;
    private String promptVersion;
    private String model;

    public static MenuFitRow of(String menuKey, Long productId, MenuFitJudgement judgement, String promptVersion, String model) {
        return new MenuFitRow(menuKey, productId, judgement.fit(), judgement.originalDish(), promptVersion, model);
    }

    public MenuFitJudgement toJudgement() {
        return MenuFitJudgement.of(fit, originalDish);
    }
}
