package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.FitJudgementPrompt;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** 적합도 판정. 상품 묶음 하나를 LLM 에 물어 저장하고, 저장된 판정 전체를 돌려준다 (트랜잭션 밖에서 조율) */
@Service
public class FitJudgementService {

    private final AiCartLlmClient llmClient;
    private final AiCartResultStore store;
    private final String system;

    public FitJudgementService(AiCartLlmClient llmClient, AiCartResultStore store) {
        this.llmClient = llmClient;
        this.store = store;
        this.system = MenuIngredientService.read(FitJudgementPrompt.TEMPLATE);
    }

    public Map<Long, FitGrade> findGrades(MenuIngredient ingredient) {
        return store.findFitGrades(ingredient.id(), FitJudgementPrompt.VERSION);
    }

    /** @return batch 를 판정해 저장한 뒤 이 재료의 판정 전체 */
    public Map<Long, FitGrade> judge(MenuIngredient ingredient, List<IngredientCandidateRow> batch) {
        LlmReply reply = llmClient.complete("fit-judgement", system,
                FitJudgementPrompt.user(ingredient.menuName(), ingredient.ingredient(), ingredient.criteria(), batch),
                FitJudgementPrompt.MAX_TOKENS);
        Map<Long, FitGrade> grades = FitJudgementPrompt.parse(reply.text(), batch);
        store.saveFitGrades(ingredient.id(), grades, FitJudgementPrompt.VERSION, llmClient.model());
        return findGrades(ingredient);
    }
}
