package com.sonchae.aicart.llm;

import java.util.List;

/** 사용자 말 해석 LLM 답에서 검증을 통과한 값. 알레르기는 아직 사용자가 쓴 이름이다 */
public record RequestInterpretationDraft(List<String> menus, List<String> allergyWords, String conditions) {
}
