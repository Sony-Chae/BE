package com.sonchae.aicart.service;

import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.ChatAnswerPrompt;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.mapper.AllergenMapper;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.stereotype.Service;

/**
 * 대화 답하기 (동작 고르기가 고를 동작이 없을 때). LLM 이 장바구니·재료 조회 도구를 보고 필요하면 불러서 답 문장을 쓴다.
 * 도구는 이미 읽어 둔 초안을 돌려줄 뿐이라 DB 를 다시 읽지 않는다. 트랜잭션 밖에서 부른다.
 *
 * <p>실패해도 대화는 끊지 않는다: 답이 없으면 화면이 원래 안내 문장을 보여 준다.
 */
@Slf4j
@Service
public class ChatAnswerService {

    private final AiCartLlmClient llmClient;
    private final AllergenMapper allergenMapper;
    private final String template;

    public ChatAnswerService(AiCartLlmClient llmClient, AllergenMapper allergenMapper) {
        this.llmClient = llmClient;
        this.allergenMapper = allergenMapper;
        this.template = MenuIngredientService.read(ChatAnswerPrompt.TEMPLATE);
    }

    /** @return 답 문장. LLM 이 실패하거나 빈 답이면 비어 있다 */
    public Optional<String> answer(DraftResponse draft, String message) {
        Map<Long, String> allergenNames = allergenMapper.findAllAllergens().stream()
                .collect(Collectors.toMap(Allergen::getId, Allergen::getName, (a, b) -> a));
        List<ToolCallback> tools = List.of(
                tool(ChatAnswerPrompt.CART_TOOL, ChatAnswerPrompt.CART_TOOL_DESCRIPTION,
                        () -> ChatAnswerPrompt.cart(draft, allergenNames)),
                tool(ChatAnswerPrompt.INGREDIENTS_TOOL, ChatAnswerPrompt.INGREDIENTS_TOOL_DESCRIPTION,
                        () -> ChatAnswerPrompt.ingredients(draft)));
        try {
            String text = llmClient.completeWithTools("chat-answer", template, ChatAnswerPrompt.user(message),
                    ChatAnswerPrompt.MAX_TOKENS, ChatAnswerPrompt.MODEL, tools).text();
            return Optional.ofNullable(text).map(String::strip).filter(t -> !t.isEmpty());
        } catch (GeneralException e) {
            log.warn("[ai-cart-chat] 답하기 실패, 안내 문장으로 대신한다: {}", e.getMessage());
            return Optional.empty();
        }
    }

    /** 입력 없는 읽기 도구. 부를 때마다 로그를 남긴다 (LLM 이 무엇을 조회했는지) */
    private static <T> ToolCallback tool(String name, String description, Supplier<T> result) {
        Supplier<T> logged = () -> {
            log.info("[ai-cart-chat] tool {}", name);
            return result.get();
        };
        return FunctionToolCallback.builder(name, logged).description(description).build();
    }
}
