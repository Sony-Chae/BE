package com.sonchae.aicart.llm;

import java.util.List;

/** ① LLM 답에서 검증을 통과한 재료 한 줄 (저장 전) */
public record MenuIngredientDraft(String ingredient, List<Long> categoryIds, List<String> nameKeywords,
                                  List<String> features, List<String> excludes, String criteria, boolean optional,
                                  boolean basic) {
}
