package com.sonchae.aicart.llm;

/** LLM 응답 글과 토큰 수. 토큰은 비용 기록용 */
public record LlmReply(String text, long inputTokens, long outputTokens) {
}
