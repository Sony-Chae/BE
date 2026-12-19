package com.sonchae.aicart.llm;

import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.ThinkingConfigBetweenTools;
import com.anthropic.models.messages.ThinkingConfigParam;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.anthropic.autoconfigure.AnthropicConnectionProperties;
import org.springframework.stereotype.Component;

/**
 * AI 장바구니 LLM 호출 (Spring AI {@link AnthropicChatModel}). 트랜잭션 안에서 부르지 않는다 — 한 번에 수 초 걸린다.
 *
 * <p>설정 근거 (실측: docs/ai-cart-measurements.md 6-2-6)
 * <ul>
 *   <li>effort low + 생각 끔(between_tools): 분류·추출이라 깊은 추론이 필요 없다. 같은 품질에서 비용·시간이 줄었다</li>
 *   <li>재시도: Anthropic SDK 기본 (429·5xx·연결 오류를 지수 백오프로 2번). 그래도 실패하면 {@code _LLM_UNAVAILABLE}</li>
 * </ul>
 * between_tools 는 Sonnet 5.5 전용이다. 모델을 바꾸면 이 값도 바꿔야 한다 (다른 모델은 400).
 *
 * <p>ChatClient 대신 ChatModel 을 직접 부른다. ChatClient 는 system·user 글을 템플릿으로 렌더링해서
 * 프롬프트 안의 JSON 중괄호를 변수로 읽는다.
 */
@Slf4j
@Component
public class AiCartLlmClient {

    private static final ThinkingConfigParam THINKING_OFF =
            ThinkingConfigParam.ofBetweenTools(ThinkingConfigBetweenTools.builder().build());

    private final AnthropicChatModel chatModel;
    private final boolean configured;

    public AiCartLlmClient(AnthropicChatModel chatModel, AnthropicConnectionProperties connection) {
        this.chatModel = chatModel;
        this.configured = connection.getApiKey() != null && !connection.getApiKey().isBlank();
    }

    public String model() {
        return chatModel.getOptions().getModel();
    }

    /**
     * @param purpose 로그에 남길 용도 ("menu-ingredients" 등)
     * @throws GeneralException 키가 없거나, 재시도 뒤에도 호출이 실패했거나, 답이 끝까지 오지 않았을 때
     */
    public LlmReply complete(String purpose, String system, String user, int maxTokens) {
        if (!configured) {
            throw new GeneralException(AiCartErrorCode._LLM_NOT_CONFIGURED);
        }
        // 호출 옵션은 기본 옵션과 합쳐지지 않고 통째로 대신 쓰인다. 기본(모델·주소)에서 복사해 바꾼다
        AnthropicChatOptions options = chatModel.getOptions().mutate()
                .maxTokens(maxTokens)
                .effort(OutputConfig.Effort.LOW)
                .thinking(THINKING_OFF)
                .build();
        Prompt prompt = new Prompt(List.of(new SystemMessage(system), new UserMessage(user)), options);

        long started = System.nanoTime();
        ChatResponse response;
        try {
            response = chatModel.call(prompt);
        } catch (AnthropicException e) {
            log.warn("[ai-cart-llm] {} 호출 실패: {}", purpose, e.getMessage());
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE, e);
        }
        Generation result = response.getResult();
        Usage usage = response.getMetadata().getUsage();
        long inputTokens = usage.getPromptTokens();
        long outputTokens = usage.getCompletionTokens();
        String stop = result == null ? null : result.getMetadata().getFinishReason();
        log.info("[ai-cart-llm] {} model={} in={} out={} stop={} {}ms", purpose, options.getModel(), inputTokens,
                outputTokens, stop, (System.nanoTime() - started) / 1_000_000);
        // max_tokens 면 JSON 이 잘렸고, refusal 이면 답이 없다
        if (result == null || !StopReason.END_TURN.toString().equals(stop)) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
        }
        return new LlmReply(result.getOutput().getText(), inputTokens, outputTokens);
    }
}
