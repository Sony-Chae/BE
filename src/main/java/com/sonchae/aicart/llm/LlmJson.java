package com.sonchae.aicart.llm;

import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** LLM 답에서 JSON 객체 꺼내기. 앞뒤 설명·코드 블록 표시는 무시하고 첫 '{' 부터 마지막 '}' 까지 읽는다 */
final class LlmJson {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private LlmJson() {
    }

    /** @throws GeneralException JSON 객체가 아닐 때 (_LLM_UNAVAILABLE) */
    static JsonNode readObject(String reply) {
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end < start) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
        }
        try {
            JsonNode root = JSON.readTree(reply.substring(start, end + 1));
            if (!root.isObject()) {
                throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
            }
            return root;
        } catch (JacksonException e) {
            throw new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE, e);
        }
    }
}
