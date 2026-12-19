package com.sonchae.aicart.constants;

/**
 * 이 요리에 이 재료로 맞는 정도. LLM 이 (메뉴 재료, 상품) 마다 한 번 판정해 ai_fit_judgement 에 둔다.
 * 선언 순서가 정렬 순서다. NO_MATCH 는 후보에서 빠지고, "이미 물어본 상품" 표시로만 쓴다.
 */
public enum FitGrade {
    /** 이 요리에 가장 흔히 쓰는 형태 (재료마다 1~5개) */
    REPRESENTATIVE,
    /** 기준에 맞아 그대로 넣으면 된다 */
    MATCH,
    /** 써도 되지만 기준에서 벗어난다 */
    AMBIGUOUS,
    /** 안 맞는다. LLM 이 목록에 적지 않은 상품 */
    NO_MATCH;

    public boolean isCandidate() {
        return this != NO_MATCH;
    }
}
