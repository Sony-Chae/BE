package com.sonchae.aicart.service;

import com.sonchae.aicart.domain.RequestInterpretation;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.aicart.llm.RequestInterpretationDraft;
import com.sonchae.aicart.llm.RequestInterpretationPrompt;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary;
import com.sonchae.allergen.domain.AllergenKeyword;
import com.sonchae.allergen.mapper.AllergenMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 사용자 말 해석 (사용자 층의 입구). 첫 문장이든 나중 대화든 같은 길로 메뉴·알레르기를 뽑는다.
 * 사용자마다 다른 말이라 저장하지 않는다. LLM 호출이라 트랜잭션 밖에서 부른다.
 */
@Service
public class RequestInterpretationService {

    private final AiCartLlmClient llmClient;
    private final AllergenMapper allergenMapper;
    private final String template;

    public RequestInterpretationService(AiCartLlmClient llmClient, AllergenMapper allergenMapper) {
        this.llmClient = llmClient;
        this.allergenMapper = allergenMapper;
        this.template = MenuIngredientService.read(RequestInterpretationPrompt.TEMPLATE);
    }

    /** @throws com.sonchae.global.payload.exception.GeneralException LLM 실패·형식 오류 (_LLM_UNAVAILABLE) */
    public RequestInterpretation interpret(String message) {
        List<Allergen> allergens = allergenMapper.findAllAllergens();
        List<AllergenKeyword> keywords = allergenMapper.findAllKeywords();
        LlmReply reply = llmClient.complete("request-interpretation",
                RequestInterpretationPrompt.system(template, allergens, keywords), message.strip(),
                RequestInterpretationPrompt.MAX_TOKENS, RequestInterpretationPrompt.MODEL);
        RequestInterpretationDraft draft = RequestInterpretationPrompt.parse(reply.text());
        return RequestInterpretation.of(draft.menus(), AllergenDictionary.of(allergens, keywords).resolve(draft.allergyWords()), draft.conditions());
    }
}
