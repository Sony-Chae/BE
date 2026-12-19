package com.sonchae.aicart.llm;

import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 적합도 판정 프롬프트와 답 검증. DB·LLM 을 모르는 순수 로직이다.
 *
 * <p>상품은 번호(1부터)로 보내고 번호로 받는다 — 상품 id 를 LLM 에 맡기지 않는다. 목록 밖 번호는 버리고,
 * 한 번호가 여러 묶음에 있으면 앞 묶음(대표 → 맞음 → 애매)을 쓴다. 보낸 상품 중 답에 없는 것은 NO_MATCH.
 */
public final class FitJudgementPrompt {

    /** 바꾸면 저장된 판정이 재료마다 다시 만들어진다. 측정: docs/ai-cart-measurements.md 6-2-3 (메뉴 단위로 잰 v3 와 같은 지시) */
    public static final String VERSION = "fit-v1";
    public static final String TEMPLATE = "prompts/ai-cart/fit-judgement-v1.txt";
    public static final int BATCH_SIZE = 30;
    public static final int MAX_TOKENS = 1000;

    private static final Map<String, FitGrade> BUCKETS = new LinkedHashMap<>();

    static {
        BUCKETS.put("대표", FitGrade.REPRESENTATIVE);
        BUCKETS.put("맞음", FitGrade.MATCH);
        BUCKETS.put("애매", FitGrade.AMBIGUOUS);
    }

    private FitJudgementPrompt() {
    }

    public static String user(String menu, String ingredient, String criteria, List<IngredientCandidateRow> batch) {
        StringBuilder sb = new StringBuilder()
                .append("메뉴: ").append(menu).append('\n')
                .append("재료: ").append(ingredient).append('\n')
                .append("기준: ").append(criteria == null ? "이 요리에 바로 쓸 수 있는 형태" : criteria).append('\n')
                .append("후보:\n");
        for (int i = 0; i < batch.size(); i++) {
            sb.append(i + 1).append(". ").append(batch.get(i).getName()).append('\n');
        }
        return sb.toString();
    }

    /**
     * @return 보낸 상품 전부의 id → 등급 (답에 없으면 NO_MATCH)
     * @throws GeneralException 답이 JSON 객체가 아닐 때 (_LLM_UNAVAILABLE)
     */
    public static Map<Long, FitGrade> parse(String reply, List<IngredientCandidateRow> batch) {
        JsonNode root = LlmJson.readObject(reply);
        Map<Long, FitGrade> grades = new LinkedHashMap<>();
        BUCKETS.forEach((key, grade) -> {
            JsonNode numbers = root.get(key);
            if (numbers == null || !numbers.isArray()) {
                return;
            }
            for (JsonNode n : numbers) {
                if (!n.isIntegralNumber() || n.asInt() < 1 || n.asInt() > batch.size()) {
                    continue;
                }
                grades.putIfAbsent(batch.get(n.asInt() - 1).getId(), grade);
            }
        });
        batch.forEach(p -> grades.putIfAbsent(p.getId(), FitGrade.NO_MATCH));
        return grades;
    }
}
