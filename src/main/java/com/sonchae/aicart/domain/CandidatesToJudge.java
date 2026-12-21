package com.sonchae.aicart.domain;

import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.ArrayList;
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
        List<Integer> starts = batchStarts(ordered.size(), size);
        Map<Long, Integer> batches = new HashMap<>();
        for (int b = 0; b < starts.size(); b++) {
            int end = b + 1 < starts.size() ? starts.get(b + 1) : ordered.size();
            for (int i = starts.get(b); i < end; i++) {
                batches.put(ordered.get(i).getId(), b);
            }
        }
        return batches;
    }

    /**
     * 묶음 시작 위치. size 개씩 자르되, 끝에 남는 상품이 size/6 개 이하면 앞 묶음에 붙인다 (30개씩이면 35개까지 한 번에).
     * 몇 개만 따로 보내면 지시문·재료·기준을 다시 보내는 값이 상품 몇 개 값보다 크다 (대신할 상품 판정에서 31번째 1개만 따로 보내 27 크레딧, 측정 6-2-11. 이 판정은 상품명만 보내 그보다 작지만 같은 낭비다).
     * 많이 늘리지 않는 건 한 번에 많이 보내면 판정이 느슨해질 수 있어서다 (측정 6-2-38)
     */
    private static List<Integer> batchStarts(int count, int size) {
        List<Integer> starts = new ArrayList<>();
        for (int from = 0; from < count; from += size) {
            starts.add(from);
        }
        int tail = count % size;
        if (starts.size() > 1 && tail > 0 && tail <= size / 6) {
            starts.removeLast();
        }
        return starts;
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
        List<Integer> starts = batchStarts(ordered.size(), size);
        for (int b = 0; b < starts.size(); b++) {
            int end = b + 1 < starts.size() ? starts.get(b + 1) : ordered.size();
            List<IngredientCandidateRow> unjudged = ordered.subList(starts.get(b), end).stream()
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
