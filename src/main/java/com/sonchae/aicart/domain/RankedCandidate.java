package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;

/** 정렬 키를 붙인 후보 1건 */
public record RankedCandidate(IngredientCandidateRow product, CandidateKey key) {

    /**
     * @param batch 판정 묶음 번호 (판정이 없으면 0)
     * @param grade LLM 판정이 없으면 null
     */
    public static RankedCandidate of(IngredientCandidateRow product, int batch, FitGrade grade) {
        int nameLength = product.getName() == null ? 0 : product.getName().replaceAll("\\s+", "").length();
        return new RankedCandidate(product, new CandidateKey(batch, grade == null ? 0 : grade.ordinal(),
                RawMaterials.mainIngredientRatio(product.getRawMaterials()), nameLength, product.getId()));
    }
}
