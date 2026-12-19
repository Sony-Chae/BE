package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 재료 하나의 후보 고르기. DB 를 모르는 순수 로직이라 정답표 측정도 이걸 그대로 부른다.
 *
 * <p>LLM 판정이 있으면 판정된 상품만 남기고, 재고 0 → 알레르기(포함·확인 필요) → 요청의 제외 id 순서로 빼고,
 * 남은 걸 {@link CandidateKey} 순(대표 → 맞음 → 애매 → 함량 …)으로 세운다.
 * 맨 앞이 추천 상품이다. 다 빠졌으면 마지막으로 비게 만든 단계가 status 가 된다.
 * unconfirmedCount 는 "확인 필요" 로 뺀 재고 있는 상품 수다 (후보가 있어도 알려준다).
 */
public record IngredientCandidates(CandidateStatus status, List<RankedCandidate> ranked, int unconfirmedCount) {

    /** LLM 판정 없이 고른다 (모든 상품이 같은 등급) */
    public static IngredientCandidates select(List<IngredientCandidateRow> matched, AllergyFilter allergyFilter,
                                              Collection<Long> excludeProductIds) {
        return select(matched, Map.of(), allergyFilter, excludeProductIds);
    }

    /** 묶음 번호 없이 (모두 0) */
    public static IngredientCandidates select(List<IngredientCandidateRow> matched, Map<Long, FitGrade> fitGrades,
                                              AllergyFilter allergyFilter, Collection<Long> excludeProductIds) {
        return select(matched, fitGrades, Map.of(), allergyFilter, excludeProductIds);
    }

    /**
     * @param fitGrades 상품 id → 맞는 정도. 비어 있으면 LLM 판정이 없는 것으로 보고 전부 후보로 둔다.
     *                  비어 있지 않으면 안 맞음(NO_MATCH)·아직 판정 안 한 상품은 뺀다
     * @param batches   상품 id → 판정 묶음 번호 ({@link CandidatesToJudge#batchIndex}). 없는 상품은 0. 정렬 맨 앞 기준
     */
    public static IngredientCandidates select(List<IngredientCandidateRow> matched, Map<Long, FitGrade> fitGrades,
                                              Map<Long, Integer> batches, AllergyFilter allergyFilter,
                                              Collection<Long> excludeProductIds) {
        if (matched.isEmpty()) {
            return empty(CandidateStatus.NOT_IN_CATALOG);
        }
        List<IngredientCandidateRow> fit = fitGrades.isEmpty() ? matched
                : matched.stream().filter(p -> {
                    FitGrade grade = fitGrades.get(p.getId());
                    return grade != null && grade.isCandidate();
                }).toList();
        if (fit.isEmpty()) {
            return empty(CandidateStatus.NO_FIT);
        }
        List<IngredientCandidateRow> inStock = fit.stream().filter(IngredientCandidateRow::isInStock).toList();
        if (inStock.isEmpty()) {
            return empty(CandidateStatus.OUT_OF_STOCK);
        }
        Map<AllergyVerdict, List<IngredientCandidateRow>> byVerdict = inStock.stream()
                .collect(Collectors.groupingBy(p -> allergyFilter.judge(p.getId(), p.getAllergy(), p.getRawMaterials())));
        List<IngredientCandidateRow> safe = byVerdict.getOrDefault(AllergyVerdict.ABSENT, List.of());
        int unconfirmed = byVerdict.getOrDefault(AllergyVerdict.UNCONFIRMED, List.of()).size();
        if (safe.isEmpty()) {
            return empty(unconfirmed > 0 ? CandidateStatus.NEEDS_CONFIRMATION : CandidateStatus.ALL_EXCLUDED_BY_ALLERGY,
                    unconfirmed);
        }
        Set<Long> excluded = Set.copyOf(excludeProductIds);
        List<RankedCandidate> ranked = safe.stream()
                .filter(p -> !excluded.contains(p.getId()))
                .map(p -> RankedCandidate.of(p, batches.getOrDefault(p.getId(), 0), fitGrades.get(p.getId())))
                .sorted((a, b) -> a.key().compareTo(b.key()))
                .toList();
        if (ranked.isEmpty()) {
            return empty(CandidateStatus.ALL_EXCLUDED_BY_REQUEST, unconfirmed);
        }
        return new IngredientCandidates(CandidateStatus.AVAILABLE, ranked, unconfirmed);
    }

    private static IngredientCandidates empty(CandidateStatus status) {
        return empty(status, 0);
    }

    private static IngredientCandidates empty(CandidateStatus status, int unconfirmedCount) {
        return new IngredientCandidates(status, List.of(), unconfirmedCount);
    }

    /** 추천 상품(맨 앞)의 판정 묶음 번호. 후보가 없으면 null */
    public Integer firstBatch() {
        return ranked.isEmpty() ? null : ranked.getFirst().key().batch();
    }

    /** after(직전 페이지 마지막 키, 첫 페이지면 null) 뒤에서 size 개 */
    public Page page(CandidateKey after, int size) {
        List<RankedCandidate> rest = after == null ? ranked
                : ranked.stream().filter(c -> c.key().compareTo(after) > 0).toList();
        List<RankedCandidate> content = rest.stream().limit(size).toList();
        CandidateKey next = rest.size() > size ? content.getLast().key() : null;
        return new Page(content, next);
    }

    /** @param nextKey 다음 페이지가 없으면 null */
    public record Page(List<RankedCandidate> content, CandidateKey nextKey) {
    }
}
