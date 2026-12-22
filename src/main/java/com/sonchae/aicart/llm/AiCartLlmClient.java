package com.sonchae.aicart.llm;

import com.anthropic.errors.AnthropicException;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.ThinkingConfigBetweenTools;
import com.anthropic.models.messages.ThinkingConfigDisabled;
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
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.ai.model.tool.ToolExecutionResult;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.stereotype.Component;

/**
 * AI 장바구니 LLM 호출 (Spring AI {@link AnthropicChatModel}). 트랜잭션 안에서 부르지 않는다 — 한 번에 수 초 걸린다.
 *
 * <p>설정 근거 (실측: docs/ai-cart-measurements.md 6-2-6)
 * <ul>
 *   <li>effort low + 생각 끔(between_tools): 분류·추출이라 깊은 추론이 필요 없다. 같은 품질에서 비용·시간이 줄었다</li>
 *   <li>재시도: Anthropic SDK 기본 (429·5xx·연결 오류를 지수 백오프로 2번). 그래도 실패하면 {@code _LLM_UNAVAILABLE}</li>
 * </ul>
 * 생각 끔 값은 모델마다 다르다: between_tools 는 Sonnet 5.5 전용이고 (다른 모델은 400), Haiku 5.5 는 disabled 를 받는다.
 *
 * <p>ChatClient 대신 ChatModel 을 직접 부른다. ChatClient 는 system·user 글을 템플릿으로 렌더링해서
 * 프롬프트 안의 JSON 중괄호를 변수로 읽는다.
 */
@Slf4j
@Component
public class AiCartLlmClient {

    private static final String SONNET_5_5 = "claude-sonnet-5-5";
    private static final ThinkingConfigParam THINKING_BETWEEN_TOOLS =
            ThinkingConfigParam.ofBetweenTools(ThinkingConfigBetweenTools.builder().build());
    private static final ThinkingConfigParam THINKING_DISABLED =
            ThinkingConfigParam.ofDisabled(ThinkingConfigDisabled.builder().build());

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
        return complete(purpose, system, user, maxTokens, model());
    }

    /**
     * 기본 모델 대신 {@code model} 로 부른다 (주소·키는 같다).
     *
     * @throws GeneralException 키가 없거나, 재시도 뒤에도 호출이 실패했거나, 답이 끝까지 오지 않았을 때
     */
    public LlmReply complete(String purpose, String system, String user, int maxTokens, String model) {
        return call(purpose, system, user, maxTokens, model, List.of());
    }

    /**
     * 도구를 주고 부른다. LLM 이 도구를 부르면 실행해 결과를 붙이고, 끝까지 답할 때까지 이어 부른다
     * (한 번의 메서드 호출 안에서 LLM 호출이 여러 번, 도구 반복은 최대 {@value #MAX_TOOL_ROUNDS}번). 도구는 읽기만 해야 한다 — 트랜잭션 밖에서 돈다.
     *
     * @throws GeneralException 키가 없거나, 재시도 뒤에도 호출이 실패했거나, 답이 끝까지 오지 않았을 때
     */
    public LlmReply completeWithTools(String purpose, String system, String user, int maxTokens, String model,
                                      List<ToolCallback> tools) {
        return call(purpose, system, user, maxTokens, model, tools);
    }

    private LlmReply call(String purpose, String system, String user, int maxTokens, String model, List<ToolCallback> tools) {
        if (!configured) {
            throw new GeneralException(AiCartErrorCode._LLM_NOT_CONFIGURED);
        }
        // 호출 옵션은 기본 옵션과 합쳐지지 않고 통째로 대신 쓰인다. 기본(모델·주소)에서 복사해 바꾼다
        AnthropicChatOptions options = chatModel.getOptions().mutate()
                .model(model)
                .maxTokens(maxTokens)
                .effort(OutputConfig.Effort.LOW)
                .thinking(thinkingOff(model))
                .toolCallbacks(tools)
                .build();
        Prompt prompt = new Prompt(List.of(new SystemMessage(system), new UserMessage(user)), options);

        long inputTokens = 0;
        long outputTokens = 0;
        for (int round = 0; ; round++) {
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
            inputTokens += usage.getPromptTokens();
            outputTokens += usage.getCompletionTokens();
            String stop = result == null ? null : result.getMetadata().getFinishReason();
            log.info("[ai-cart-llm] {} model={} in={} out={} stop={} {}ms", purpose, options.getModel(), usage.getPromptTokens(),
                    usage.getCompletionTokens(), stop, (System.nanoTime() - started) / 1_000_000);
            // 무엇을 묻고 무엇을 답했는지 (2026-12-21: 답을 남기지 않아 "들어간" 이 빼기로 읽힌 일을 뒤에 확인할 수 없었다).
            // system 은 버전으로 알 수 있어 남기지 않는다. 길면 잘라서 한 줄로
            log.info("[ai-cart-llm] {} user={} reply={}", purpose, oneLine(user), oneLine(result == null ? null : result.getOutput().getText()));
            // 도구를 불렀으면 실행해 결과를 붙여 다시 부른다. Spring AI 2.0 의 ChatModel 은 이 반복을 하지 않는다 (ChatClient 의 몫)
            if (!tools.isEmpty() && response.hasToolCalls() && round < MAX_TOOL_ROUNDS) {
                ToolExecutionResult executed = TOOL_CALLING.executeToolCalls(prompt, response);
                prompt = new Prompt(executed.conversationHistory(), options);
                continue;
            }
            // max_tokens 면 JSON 이 잘렸고, refusal 이면 답이 없다. 도구를 너무 많이 불러도 여기서 끝난다
            if (result == null || !StopReason.END_TURN.toString().equals(stop)) {
                throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
            }
            return new LlmReply(result.getOutput().getText(), inputTokens, outputTokens);
        }
    }

    /** 도구 호출 반복 한도. 읽기 도구 두 개라 보통 1번이면 끝난다 */
    private static final int MAX_TOOL_ROUNDS = 3;
    private static final ToolCallingManager TOOL_CALLING = ToolCallingManager.builder().build();

    private static final int LOG_MAX = 600;

    /** 로그 한 줄용: 줄바꿈을 지우고 너무 길면 자른다 */
    static String oneLine(String text) {
        if (text == null) {
            return "";
        }
        String flat = text.replaceAll("\\s+", " ").strip();
        return flat.length() <= LOG_MAX ? flat : flat.substring(0, LOG_MAX) + "…(" + flat.length() + "자)";
    }

    /** 생각 끔: Sonnet 5.5 는 between_tools 만 받고 disabled 는 400, 그 밖(Haiku 5.5)은 disabled */
    static ThinkingConfigParam thinkingOff(String model) {
        return model.startsWith(SONNET_5_5) ? THINKING_BETWEEN_TOOLS : THINKING_DISABLED;
    }
}
