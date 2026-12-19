package com.sonchae.aicart.mapper.dto;

import com.sonchae.aicart.constants.FitGrade;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** ai_fit_judgement 한 줄 */
@Getter
@NoArgsConstructor
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class FitJudgementRow {
    private Long menuIngredientId;
    private Long productId;
    private FitGrade grade;
    private String promptVersion;
    private String model;

    public static FitJudgementRow of(Long menuIngredientId, Long productId, FitGrade grade, String promptVersion,
                                     String model) {
        return new FitJudgementRow(menuIngredientId, productId, grade, promptVersion, model);
    }
}
