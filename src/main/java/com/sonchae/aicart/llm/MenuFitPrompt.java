package com.sonchae.aicart.llm;

import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.domain.MenuFitJudgement;
import com.sonchae.aicart.mapper.dto.SubstituteProductRow;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.JsonNode;

/**
 * 메뉴 적합 확인 프롬프트와 답 검증. DB·LLM 을 모르는 순수 로직이다.
 *
 * <p>대신할 상품 판정 앞에서 "이 상품을 쓰면 결과가 사용자가 말한 메뉴인가" 하나만 묻는다. 범위는 메뉴 이름 그대로다
 * ("토마토 파스타" 면 크림 토마토는 아님, "파스타" 면 둘 다). 상품마다 원래 무슨 요리용인지("원래요리")를 먼저 적게 하고 그 요리를
 * 목표 메뉴와 비교시킨다 — 번호만 답하게 하면 "이 상품으로 만들 수 있나" 로 느슨해진다 (측정 6-2-37~40). 원래요리는 저장해 애매 상품 안내에 쓴다. 아님(다른 요리, 이름만 겹침)은 여기서 걸러 대신할 상품 판정에 보내지 않는다
 * — 대신할 상품 판정이 느슨해져도 다른 요리가 재료를 덮지 못하게. 재료 그 자체(카레 가루)는 맞음다: 재료인지 대신하는 상품인지는
 * 대신할 상품 판정이 가른다. 포함되지만 완전히 같은 요리인지 애매한 상품은 애매로 따로 받는다.
 *
 * <p>상품은 번호(1부터)로 보내고 번호로 받는다. 목록 밖 번호는 버리고, 답에 없는 상품은 아님 (확실하지 않으면 아님).
 * 맞음과 애매에 다 있으면 맞음. 프롬프트 단어 "일치" 가 코드의 맞음(MATCH)이다 (프롬프트를 고칠 때 같이 바꾼다).
 */
public final class MenuFitPrompt {

    public static final String VERSION = "menu-fit-v5";
    public static final String TEMPLATE = "prompts/ai-cart/menu-fit-v5.txt";
    /** 상품명 + 원재료 앞부분만 보내 한 상품이 짧다. 메뉴 이름 검색 상한(90)이 두 번에 나뉜다 */
    public static final int BATCH_SIZE = 50;
    /** 원래요리를 상품마다 적어 답이 길다 (50개 약 800 토큰) */
    public static final int MAX_TOKENS = 1500;
    /** ai_menu_fit.original_dish 길이 */
    private static final int MAX_DISH_LENGTH = 100;
    /** 원재료 앞부분 글자 수. 크림·볶음밥 같은 단서는 대개 상품명과 원재료 앞쪽에 있다 */
    static final int RAW_HEAD = 60;

    private MenuFitPrompt() {
    }

    public static String user(String menu, List<SubstituteProductRow> batch) {
        StringBuilder sb = new StringBuilder()
                .append("목표 메뉴: ").append(menu).append('\n')
                .append("상품:\n");
        for (int i = 0; i < batch.size(); i++) {
            SubstituteProductRow p = batch.get(i);
            sb.append(i + 1).append(". ").append(p.getName()).append(" | ").append(head(p.getRawMaterials())).append('\n');
        }
        return sb.toString();
    }

    /**
     * @return 보낸 상품 전부의 id → 맞음 | 애매 | 아님 (답에 없으면 아님) + 원래요리 (없으면 null, 길면 자른다)
     * @throws GeneralException 답이 JSON 객체가 아닐 때 (_LLM_UNAVAILABLE)
     */
    public static Map<Long, MenuFitJudgement> parse(String reply, List<SubstituteProductRow> batch) {
        JsonNode root = LlmJson.readObject(reply);
        Map<Long, MenuFit> fits = new LinkedHashMap<>();
        put(fits, root.get("일치"), batch, MenuFit.MATCH);
        put(fits, root.get("애매"), batch, MenuFit.AMBIGUOUS);
        batch.forEach(p -> fits.putIfAbsent(p.getId(), MenuFit.NO_MATCH));

        JsonNode dishes = root.get("원래요리");
        Map<Long, MenuFitJudgement> result = new LinkedHashMap<>();
        for (int i = 0; i < batch.size(); i++) {
            Long id = batch.get(i).getId();
            JsonNode dish = dishes == null || !dishes.isObject() ? null : dishes.get(String.valueOf(i + 1));
            String name = dish == null || !dish.isString() || dish.asString().isBlank() ? null : dish.asString().strip();
            result.put(id, MenuFitJudgement.of(fits.get(id),
                    name == null || name.length() <= MAX_DISH_LENGTH ? name : name.substring(0, MAX_DISH_LENGTH)));
        }
        return result;
    }

    private static void put(Map<Long, MenuFit> fits, JsonNode numbers, List<SubstituteProductRow> batch, MenuFit fit) {
        if (numbers == null || !numbers.isArray()) {
            return;
        }
        for (JsonNode n : numbers) {
            if (n.isIntegralNumber() && n.asInt() >= 1 && n.asInt() <= batch.size()) {
                fits.putIfAbsent(batch.get(n.asInt() - 1).getId(), fit);
            }
        }
    }

    /** 상품을 BATCH_SIZE 이하 묶음으로 고르게 나눈다 */
    public static <T> List<List<T>> batches(List<T> products) {
        List<List<T>> batches = new ArrayList<>();
        if (products.isEmpty()) {
            return batches;
        }
        int count = (products.size() + BATCH_SIZE - 1) / BATCH_SIZE;
        int size = (products.size() + count - 1) / count;
        for (int from = 0; from < products.size(); from += size) {
            batches.add(products.subList(from, Math.min(from + size, products.size())));
        }
        return batches;
    }

    static String head(String rawMaterials) {
        String raw = SubstitutePrompt.raw(rawMaterials);
        return raw.length() <= RAW_HEAD ? raw : raw.substring(0, RAW_HEAD) + "…";
    }
}
