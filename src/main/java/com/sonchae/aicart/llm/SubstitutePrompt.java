package com.sonchae.aicart.llm;

import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.mapper.dto.SubstituteProductRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/**
 * ②' 대신할 상품 판정 프롬프트와 답 검증. DB·LLM 을 모르는 순수 로직이다.
 *
 * <p>프롬프트 단어 → 코드: "재료" = 완전 대신함 (covers), "선택" = 들어 있음 (contained), 답에 없음 = 대신 안 함.
 * 프롬프트 단어는 다음에 프롬프트를 고칠 때 같이 바꾼다 (바꾸면 버전이 바뀌어 다시 판정·측정해야 한다).
 *
 * <p>상품은 번호로, 재료는 이름으로 받는다. 무엇을 대신하는지는 LLM 이 요리와 비교해 정하고, 코드는 정의를 적용하고 검증만 한다.
 * <ul>
 *   <li>완제품 = 이 상품 하나로 요리가 완성된다 → 취향 재료를 뺀 칸 전부</li>
 *   <li>일부 = 재료 두 가지 이상을 대신한다. 목록 밖 재료 이름은 버리고, 남은 게 한 칸이면 재료 그 자체라 NONE (그 칸의 재료 후보).
 *       답의 "선택" = 들어 있음 (없어도 되지만 따로 넣으면 더 채워지는 재료) 은 두 가지에 세지 않고, "재료" 에도 있으면
 *       완전 대신함으로 본다</li>
 *   <li>목록 밖 번호는 버린다. 한 상품이 두 곳에 있으면 완제품. 답에 없는 상품은 NONE</li>
 * </ul>
 * 기본 조미료는 처음부터 담지 않으니 보내지도 받지도 않는다.
 */
public final class SubstitutePrompt {

    /**
     * 바꾸면 저장된 판정이 메뉴마다 다시 만들어진다. 측정: docs/ai-cart-measurements.md 6-2-10 (v1), 6-2-11 (v2).
     * v3 (6-2-12) 는 원재료를 자르지 않고 완제품도 재료를 적게 했다. v4 는 완제품을 "이 상품 하나로 이 요리가 완성된다" 로 정의해
     * 요리와 비교하게 했다 (3분카레는 카레라이스의 완제품이 아니라 일부, 완제품은 칸을 나열하지 않아 빠뜨리지 않는다).
     * v7 (6-2-30·31) 은 재료의 이 요리에서의 역할로 보고, 완제품 = 필수 구성 요소, 재료마다 대신함·선택·대신 안 함으로 나눈다.
     */
    public static final String VERSION = "substitute-v7";
    public static final String TEMPLATE = "prompts/ai-cart/substitute-v7.txt";
    /** 한 번에 보내는 상품 상한. 넘으면 고르게 나눈다 (31개 → 16 + 15, 1개만 따로 보내지 않게) */
    public static final int BATCH_SIZE = 30;
    public static final int MAX_TOKENS = 2000;
    /** 일부는 재료 두 가지 이상. 한 칸만 대신하면 재료 그 자체다 */
    private static final int MIN_PARTIAL_COVERS = 2;

    private SubstitutePrompt() {
    }

    public static String user(String menu, List<MenuIngredient> ingredients, List<SubstituteProductRow> batch) {
        StringBuilder sb = new StringBuilder()
                .append("메뉴: ").append(menu).append('\n')
                .append("재료:\n");
        for (MenuIngredient i : judgeable(ingredients)) {
            sb.append("- ").append(i.ingredient()).append(i.optional() ? " (취향)" : "").append(": ")
                    .append(i.criteria() == null ? "이 요리에 바로 쓸 수 있는 형태" : i.criteria()).append('\n');
        }
        sb.append("상품:\n");
        for (int i = 0; i < batch.size(); i++) {
            SubstituteProductRow p = batch.get(i);
            sb.append(i + 1).append(". ").append(p.getName()).append(" | ").append(raw(p.getRawMaterials())).append('\n');
        }
        return sb.toString();
    }

    /**
     * @return 보낸 상품 전부의 id → 판정 (답에 없으면 NONE)
     * @throws com.sonchae.global.payload.exception.GeneralException 답이 JSON 객체가 아닐 때 (_LLM_UNAVAILABLE)
     */
    public static Map<Long, Substitute> parse(String reply, List<SubstituteProductRow> batch, List<MenuIngredient> ingredients) {
        JsonNode root = LlmJson.readObject(reply);
        Map<Long, Substitute> result = new LinkedHashMap<>();

        Map<String, MenuIngredient> byName = new HashMap<>();
        judgeable(ingredients).forEach(i -> byName.putIfAbsent(compact(i.ingredient()), i));
        List<Long> whole = judgeable(ingredients).stream().filter(i -> !i.optional()).map(MenuIngredient::id).toList();
        for (JsonNode n : array(root.get("완제품"))) {
            product(n, batch).ifPresent(id -> result.putIfAbsent(id, Substitute.of(SubstituteKind.READY_MEAL, whole)));
        }
        for (JsonNode entry : array(root.get("일부"))) {
            if (!entry.isObject()) {
                continue;
            }
            product(entry.get("번호"), batch).ifPresent(id -> {
                List<Long> covers = covers(entry.get("재료"), byName);
                if (covers.size() >= MIN_PARTIAL_COVERS) {
                    List<Long> contained = covers(entry.get("선택"), byName).stream().filter(i -> !covers.contains(i)).toList();
                    result.putIfAbsent(id, Substitute.of(SubstituteKind.PARTIAL, covers, contained));
                }
            });
        }
        batch.forEach(p -> result.putIfAbsent(p.getId(), Substitute.none()));
        return result;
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

    /** 기본 조미료는 처음부터 담지 않아서 대신할 것도 없다 */
    private static List<MenuIngredient> judgeable(List<MenuIngredient> ingredients) {
        return ingredients.stream().filter(i -> !i.basic()).toList();
    }

    private static List<Long> covers(JsonNode names, Map<String, MenuIngredient> byName) {
        Set<MenuIngredient> found = new LinkedHashSet<>();
        for (JsonNode n : array(names)) {
            if (n.isString() && byName.containsKey(compact(n.asString()))) {
                found.add(byName.get(compact(n.asString())));
            }
        }
        return found.stream().sorted((a, b) -> Integer.compare(a.seq(), b.seq())).map(MenuIngredient::id).toList();
    }

    private static Optional<Long> product(JsonNode n, List<SubstituteProductRow> batch) {
        if (n == null || !n.isIntegralNumber() || n.asInt() < 1 || n.asInt() > batch.size()) {
            return Optional.empty();
        }
        return Optional.of(batch.get(n.asInt() - 1).getId());
    }

    private static List<JsonNode> array(JsonNode node) {
        List<JsonNode> items = new ArrayList<>();
        if (node != null && node.isArray()) {
            node.forEach(items::add);
        }
        return items;
    }

    static String raw(String rawMaterials) {
        if (rawMaterials == null || rawMaterials.isBlank()) {
            return "(원재료 정보 없음)";
        }
        return rawMaterials.replaceAll("\\s+", " ").strip();
    }

    private static String compact(String s) {
        return s.replaceAll("\\s+", "");
    }
}
