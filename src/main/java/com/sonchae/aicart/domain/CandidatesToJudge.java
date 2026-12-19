package com.sonchae.aicart.domain;

import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * LLM 에 맞는 정도를 물어볼 상품 고르기. 검색 결과가 수백 개라 한 번에 앞 몇 개만 보낸다.
 *
 * <p>순서: 제외어가 든 상품은 뒤로 → 특징어가 많이 든 순 → 이름(공백 제외) 짧은 순 → 상품 id 순.
 * 특징어·제외어는 ① 메뉴 → 재료 단계 LLM 이 재료마다 낸다 (치즈 → 특징어 "슬라이스·체다", 고추장 → 제외어 "초고추장").
 * 함량 순으로 자르면 맞는 상품이 잘려서 쓰지 않는다 (측정: docs/ai-cart-measurements.md 0절, Hit@10 64% → 91%).
 */
public record CandidatesToJudge(List<String> features, List<String> excludes) {

    public CandidatesToJudge {
        features = normalize(features);
        excludes = normalize(excludes);
    }

    public static CandidatesToJudge of(List<String> features, List<String> excludes) {
        return new CandidatesToJudge(features, excludes);
    }

    /**
     * 판정 순서({@link #order})로 size 개씩 자른 묶음 번호 (상품 id → 0부터). 검색 결과가 같으면 누가 물어도 같다
     * (알레르기·재고·요청 제외와 무관). 후보 정렬의 맨 앞 기준이 된다.
     */
    public Map<Long, Integer> batchIndex(List<IngredientCandidateRow> matched, int size) {
        List<IngredientCandidateRow> ordered = order(matched);
        Map<Long, Integer> batches = new HashMap<>();
        for (int i = 0; i < ordered.size(); i++) {
            batches.put(ordered.get(i).getId(), i / size);
        }
        return batches;
    }

    /**
     * 다음에 판정할 묶음: 아직 판정 안 한 상품 중 usable(이 사용자에게 남을 상품 — 재고·알레르기·요청 제외 통과)이
     * 하나라도 있는 첫 묶음의, 판정 안 한 상품들. 없으면 빈 목록 — 판정해 봐야 이 사용자에게 남을 상품이 없다
     * (우유 알레르기의 치즈 칸). 묶음 경계는 {@link #batchIndex} 와 같다.
     */
    public List<IngredientCandidateRow> nextBatch(List<IngredientCandidateRow> matched, Collection<Long> judgedIds, int size,
                                                  Predicate<IngredientCandidateRow> usable) {
        Set<Long> judged = Set.copyOf(judgedIds);
        List<IngredientCandidateRow> ordered = order(matched);
        for (int from = 0; from < ordered.size(); from += size) {
            List<IngredientCandidateRow> unjudged = ordered.subList(from, Math.min(from + size, ordered.size())).stream()
                    .filter(p -> !judged.contains(p.getId()))
                    .toList();
            if (unjudged.stream().anyMatch(usable)) {
                return unjudged;
            }
        }
        return List.of();
    }

    /** 아직 판정하지 않은 상품 중 앞에서 size 개 (측정용) */
    public List<IngredientCandidateRow> nextBatch(List<IngredientCandidateRow> matched, Collection<Long> judgedIds, int size) {
        Set<Long> judged = Set.copyOf(judgedIds);
        return order(matched).stream().filter(p -> !judged.contains(p.getId())).limit(size).toList();
    }

    public List<IngredientCandidateRow> order(List<IngredientCandidateRow> matched) {
        Comparator<IngredientCandidateRow> byExclude = Comparator.comparing(p -> containsAny(name(p), excludes));
        Comparator<IngredientCandidateRow> byFeatureHits = Comparator.comparingLong(p -> -countHits(name(p), features));
        return matched.stream()
                .sorted(byExclude.thenComparing(byFeatureHits)
                        .thenComparingInt(p -> name(p).length())
                        .thenComparingLong(IngredientCandidateRow::getId))
                .toList();
    }

    private static String name(IngredientCandidateRow p) {
        return p.getName() == null ? "" : strip(p.getName());
    }

    private static boolean containsAny(String name, List<String> words) {
        return words.stream().anyMatch(name::contains);
    }

    private static long countHits(String name, List<String> words) {
        return words.stream().filter(name::contains).count();
    }

    private static List<String> normalize(List<String> words) {
        return words == null ? List.of()
                : words.stream().map(CandidatesToJudge::strip).filter(w -> !w.isEmpty()).distinct().toList();
    }

    private static String strip(String s) {
        return s.replaceAll("\\s+", "");
    }
}
