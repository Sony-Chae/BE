package com.sonchae.aicart.llm;

/**
 * 사용자가 요리에 더 넣고 싶다고 한 재료 (그 요리의 재료 목록에 없는 것) 하나의 단서 만들기.
 * 답 형식과 검증은 {@link MenuIngredientPrompt} 와 같다 (재료 하나짜리 목록).
 */
public final class ExtraIngredientPrompt {

    /** 바꾸면 저장된 추가 재료 단서가 다시 만들어진다 */
    public static final String VERSION = "extra-v1";
    public static final String TEMPLATE = "prompts/ai-cart/extra-ingredient-v1.txt";
    public static final int MAX_TOKENS = 500;
    /** 재료 하나라 싼 모델 (사용자 말 해석과 같음) */
    public static final String MODEL = RequestInterpretationPrompt.MODEL;

    private ExtraIngredientPrompt() {
    }

    public static String user(String menuName, String ingredient) {
        return "메뉴: " + menuName.strip() + "\n더 넣을 재료: " + ingredient.strip();
    }
}
