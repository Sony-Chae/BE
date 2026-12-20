package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.domain.ChatAction;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.ChatActionPrompt;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.allergen.domain.AllergenDictionary;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.allergen.mapper.AllergenMapper;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * 대화 동작 고르기 (LLM 1번). 사용자마다 다른 말이라 저장하지 않는다. 트랜잭션 밖에서 부른다.
 * 알레르기 이름을 23종으로 바꾸는 건 코드 ({@link AllergenDictionary}, 사용자 말 해석과 같은 사전).
 */
@Service
public class ChatActionService {

    private final AiCartLlmClient llmClient;
    private final AllergenMapper allergenMapper;
    private final String template;

    public ChatActionService(AiCartLlmClient llmClient, AllergenMapper allergenMapper) {
        this.llmClient = llmClient;
        this.allergenMapper = allergenMapper;
        this.template = MenuIngredientService.read(ChatActionPrompt.TEMPLATE);
    }

    /** 장바구니가 있을 때 사용자 말 한 마디. @throws com.sonchae.global.payload.exception.GeneralException LLM 실패 (_LLM_UNAVAILABLE) */
    public List<ChatAction> choose(DraftView view, String message) {
        return complete(ChatActionPrompt.user(view, message));
    }

    /** 첫 요청의 조건 (칸만 있고 장바구니를 꾸리기 전) */
    public List<ChatAction> chooseForConditions(DraftView view, String conditions) {
        return complete(ChatActionPrompt.userBeforeCart(view, conditions));
    }

    /** ALLERGY 동작의 이름들을 23종으로. 동작이 없으면 빈 결과 */
    public Resolution resolveAllergies(List<ChatAction> actions) {
        List<String> words = actions.stream().filter(a -> a.type() == ChatActionType.ALLERGY).flatMap(a -> a.targets().stream()).toList();
        if (words.isEmpty()) {
            return Resolution.of(List.of());
        }
        return AllergenDictionary.of(allergenMapper.findAllAllergens(), allergenMapper.findAllKeywords()).resolve(words);
    }

    private List<ChatAction> complete(String user) {
        LlmReply reply = llmClient.complete("chat-action", template, user, ChatActionPrompt.MAX_TOKENS, ChatActionPrompt.MODEL);
        return ChatActionPrompt.parse(reply.text());
    }
}
