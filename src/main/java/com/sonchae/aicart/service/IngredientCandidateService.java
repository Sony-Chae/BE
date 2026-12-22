package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.controller.dto.request.IngredientCandidateSearchRequest;
import com.sonchae.aicart.controller.dto.request.MenuIngredientCandidateRequest;
import com.sonchae.aicart.controller.dto.response.IngredientCandidateResponse;
import com.sonchae.aicart.controller.dto.response.IngredientCandidatesResponse;
import com.sonchae.aicart.constants.AllergySource;
import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.CandidateStatus;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.domain.AppliedAllergies;
import com.sonchae.aicart.domain.Calories;
import com.sonchae.aicart.domain.RankedCandidate;
import com.sonchae.aicart.domain.CandidateCursor;
import com.sonchae.aicart.domain.CandidateKey;
import com.sonchae.aicart.domain.CandidatesToJudge;
import com.sonchae.aicart.domain.IngredientCandidates;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.llm.FitJudgementPrompt;
import com.sonchae.allergen.domain.AllergenDictionary;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.allergen.domain.AllergenKeyword;
import com.sonchae.allergen.domain.AllergenMatcher;
import com.sonchae.allergen.mapper.AllergenMapper;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.util.LikeEscaper;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 장바구니 ② 재료 → 후보 검색.
 *
 * <ul>
 *   <li>{@link #search}: 소분류·검색어를 직접 받는다. LLM 을 쓰지 않는다 (측정·수동 검색용)</li>
 *   <li>{@link #searchForMenuIngredient}: ① 이 저장한 메뉴 재료로 찾고, LLM 적합도 판정(대표·맞음·애매)으로 거르고 세운다</li>
 * </ul>
 *
 * <p>DB 에서는 소분류·상품명으로 넓게 읽기만 하고, 재고·알레르기·제외·정렬·페이지는 {@link IngredientCandidates} 가 한다.
 * 재료 하나당 많아야 수백 건이라 메모리에서 처리한다 (2026-12-17 덤프 기준 햄 169, 어묵 253).
 */
@Service
@RequiredArgsConstructor
public class IngredientCandidateService {

    /**
     * 기타가공품. 원본 식품 유형이 비었거나 막연해 분류 규칙에 안 걸린 상품이 모인 칸이라 (643개, 고춧가루·떡볶이떡·김밥김 등)
     * 검색어가 있으면 항상 같이 찾는다. 검색어 없이 소분류 전체를 볼 때는 더하지 않는다 (643개가 통째로 들어온다).
     */
    private static final long ETC_PROCESSED_CATEGORY_ID = 1101L;

    /**
     * 넓혀 찾을 때 빼는 소분류: 과자·쿠키(101), 초콜릿·캔디·껌(102), 아이스크림(104), 음료 전부(201~206),
     * 영유아식·건강식품·환자식(1001~1003). 이름에 재료가 들어 있어도 요리 재료로 사지 않는다 (감자칩, 당근주스).
     * 빵(103)·떡(105)·견과(106)는 재료로 쓰므로 둔다. V2__create_category.sql 의 고정 id.
     */
    static final List<Long> NOT_INGREDIENT_CATEGORY_IDS =
            List.of(101L, 102L, 104L, 201L, 202L, 203L, 204L, 205L, 206L, 1001L, 1002L, 1003L);

    /**
     * 한 요청에서 LLM 판정을 부르는 최대 횟수 (한 번에 수 초). 처음 판정 1번 + 후보가 다 빠졌을 때 다음 묶음 1번.
     * 그래도 없으면 지금 상태로 돌려주고, 다음 요청이 이어서 다음 묶음을 판정한다 (판정은 저장되므로).
     */
    private static final int MAX_JUDGE_CALLS_PER_REQUEST = 2;

    private final ProductMapper productMapper;
    private final AllergenMapper allergenMapper;
    private final MenuIngredientService menuIngredientService;
    private final FitJudgementService fitJudgementService;
    private final AiCartAllergyService aiCartAllergyService;
    private final SubstituteService substituteService;

    @Transactional(readOnly = true)
    public IngredientCandidatesResponse search(IngredientCandidateSearchRequest request) {
        CandidateKey after = request.cursor() == null ? null : CandidateCursor.decode(request.cursor());

        List<AllergenKeyword> keywords = allergenMapper.findAllKeywords();
        Resolution allergies = AllergenDictionary.of(allergenMapper.findAllAllergens(), keywords).resolve(request.allergies());
        AllergyFilter allergyFilter = AllergyFilter.of(allergies, AllergenMatcher.from(keywords));

        IngredientCandidates candidates = IngredientCandidates.select(
                findMatched(request.categoryIds(), request.keywords()), allergyFilter, request.excludeProductIds());
        IngredientCandidates.Page page = candidates.page(after, request.size());

        List<IngredientCandidateResponse> content = page.content().stream().map(IngredientCandidateResponse::from).toList();
        String nextCursor = page.nextKey() == null ? null : CandidateCursor.encode(page.nextKey());
        return IngredientCandidatesResponse.of(candidates.status(), AllergySource.REQUEST, allergies,
                candidates.unconfirmedCount(), CursorResponse.of(content, nextCursor));
    }

    /**
     * 메뉴 재료 하나의 후보. 트랜잭션을 걸지 않는다 — LLM 판정(수 초)이 끼어 있고, 읽기·쓰기는 각각 짧게 연다.
     *
     * <ol>
     *   <li>검색 (소분류 + 검색어 + 기타가공품, 못 찾으면 넓혀서 — {@link #findMatched}). 이 메뉴의 재료 여러 개를 대신하는 상품(완제품·양념·재료 묶음, ②')은 뺀다.
     *       그 판정이 아직 없으면 먼저 판정한다 — 대신할 상품 API 보다 먼저 불러도 결과가 같게</li>
     *   <li>판정 순서(제외어 든 상품 뒤로 → 특징어 많은 순 → 이름 짧은 순)로 30개씩 묶음을 나눈다. 누가 물어도 같다</li>
     *   <li>판정된 대표·맞음·애매만 남기고 재고·알레르기·요청 제외로 뺀 뒤 묶음 → 대표 → 맞음 → 애매 → 함량 … 순</li>
     *   <li>이 사용자에게 남을 상품(재고·알레르기·제외 통과)이 있는데 아직 판정 안 한 묶음이, 지금 추천 상품의 묶음보다 앞이면
     *       그 묶음을 판정한다. 남을 상품이 없으면 판정하지 않는다 (우유 알레르기의 치즈 칸). 안 맞음으로 판정한 상품은 되살리지 않는다</li>
     * </ol>
     * 판정은 공용이지만 묶음이 정렬 맨 앞이라, 다른 사람의 요청이 판정을 늘려도 내 추천 상품은 바뀌지 않는다 (6-2-9).
     */
    public IngredientCandidatesResponse searchForMenuIngredient(Long userId, Long menuIngredientId,
                                                                MenuIngredientCandidateRequest request) {
        CandidateKey after = request.cursor() == null ? null : CandidateCursor.decode(request.cursor());
        MenuIngredient ingredient = menuIngredientService.get(menuIngredientId);
        AppliedAllergies allergies = aiCartAllergyService.resolve(userId, request.allergies());
        IngredientCandidates candidates = request.unlabeledOnly()
                ? selectUnlabeled(ingredient, allergies.filter(), request.excludeProductIds())
                : select(ingredient, allergies.filter(), request.excludeProductIds());
        IngredientCandidates.Page page = candidates.page(after, request.size());

        List<IngredientCandidateResponse> content = page.content().stream().map(IngredientCandidateResponse::from).toList();
        String nextCursor = page.nextKey() == null ? null : CandidateCursor.encode(page.nextKey());
        return IngredientCandidatesResponse.of(candidates.status(), allergies.source(), allergies.resolution(),
                candidates.unconfirmedCount(), CursorResponse.of(content, nextCursor));
    }

    /**
     * 칸 채우기용: 이 칸의 추천 상품 (화면 후보 목록의 맨 앞과 같다). 쓸 수 있는 후보가 없으면 빈 값.
     * 필요하면 판정한다 (LLM) — 칸 채우기는 덮어야 하는 칸만 부른다.
     */
    public Optional<Long> findRecommendedProductId(Long menuIngredientId, AllergyFilter allergyFilter) {
        return findRecommendedProductId(menuIngredientId, allergyFilter, false);
    }

    /**
     * @param lowCalorie 열량 낮게 (다이어트 중): 추천 상품과 판정 묶음이 같고 기준에 맞는 후보 (대표·맞음을 한데 묶는다 —
     *                   저지방 같은 상품은 "가장 흔한 형태"가 아니라 맞음에 들어간다) 중 열량 표시가 있고 100g당 열량이
     *                   가장 낮은 상품. 애매는 섞지 않는다 (대표·맞음이 없을 때만 애매끼리).
     *                   열량 표시가 있는 후보가 없으면 그대로다 ({@link Calories#preferLower})
     */
    public Optional<Long> findRecommendedProductId(Long menuIngredientId, AllergyFilter allergyFilter, boolean lowCalorie) {
        IngredientCandidates candidates = select(menuIngredientService.get(menuIngredientId), allergyFilter, List.of());
        List<RankedCandidate> ranked = candidates.ranked();
        if (!lowCalorie || ranked.isEmpty()) {
            return ranked.stream().findFirst().map(c -> c.product().getId());
        }
        CandidateKey top = ranked.getFirst().key();
        int match = FitGrade.MATCH.ordinal();
        List<RankedCandidate> tier = ranked.stream()
                .filter(c -> c.key().batch() == top.batch()
                        && (top.fitRank() <= match ? c.key().fitRank() <= match : c.key().fitRank() == top.fitRank()))
                .toList();
        return Optional.of(Calories.preferLower(tier, c -> c.product().getKcalPer100()).getFirst().product().getId());
    }

    /**
     * 장바구니에서 이 칸을 못 채운 이유 (상품 없음·맞는 상품 없음·품절·알레르기·표시 없음). 저장된 판정만 보고 LLM 은 부르지 않는다.
     * 칸 채우기가 이미 판정을 끝낸 뒤 비어 있는 칸에만 쓴다
     */
    public IngredientCandidates coverStatus(Long menuIngredientId, AllergyFilter allergyFilter) {
        MenuIngredient ingredient = menuIngredientService.get(menuIngredientId);
        Set<Long> substitutes = substituteService.findSubstituteProductIds(ingredient.menuName());
        List<IngredientCandidateRow> matched = findMatched(ingredient.categoryIds(), ingredient.nameKeywords()).stream()
                .filter(p -> !substitutes.contains(p.getId()))
                .toList();
        return IngredientCandidates.select(matched, fitJudgementService.findGrades(ingredient), allergyFilter, List.of());
    }

    /**
     * 알레르기 표시가 없어 "확인 필요" 로 뺀 상품만, 보통 후보와 같은 순서로 ([재료 직접 고르기]).
     * 저장된 판정만 쓰고 LLM 은 부르지 않는다. 알레르기가 들어 있다고 판정된 상품(PRESENT)은 여기에도 없다
     */
    private IngredientCandidates selectUnlabeled(MenuIngredient ingredient, AllergyFilter allergyFilter,
                                                 Collection<Long> excludeProductIds) {
        Set<Long> substitutes = substituteService.findSubstituteProductIds(ingredient.menuName());
        List<IngredientCandidateRow> unlabeled = findMatched(ingredient.categoryIds(), ingredient.nameKeywords()).stream()
                .filter(p -> !substitutes.contains(p.getId()))
                .filter(p -> allergyFilter.judge(p.getId(), p.getAllergy(), p.getRawMaterials()) == AllergyVerdict.UNCONFIRMED)
                .toList();
        Set<Long> ids = unlabeled.stream().map(IngredientCandidateRow::getId).collect(java.util.stream.Collectors.toSet());
        return IngredientCandidates.select(unlabeled, fitJudgementService.findGrades(ingredient),
                allergyFilter.withConfirmed(ids), excludeProductIds);
    }

    /** 검색 → 이 메뉴의 대신할 상품 빼기 → 판정·거르기·정렬 (화면 후보와 칸 채우기가 같은 길을 쓴다) */
    private IngredientCandidates select(MenuIngredient ingredient, AllergyFilter allergyFilter, Collection<Long> excludeProductIds) {
        Set<Long> substitutes = substituteService.findSubstituteProductIds(ingredient.menuName());
        List<IngredientCandidateRow> matched = findMatched(ingredient.categoryIds(), ingredient.nameKeywords()).stream()
                .filter(p -> !substitutes.contains(p.getId()))
                .toList();
        return selectJudged(ingredient, matched, allergyFilter, excludeProductIds);
    }

    private IngredientCandidates selectJudged(MenuIngredient ingredient, List<IngredientCandidateRow> matched,
                                              AllergyFilter allergyFilter, Collection<Long> excludeProductIds) {
        if (matched.isEmpty()) {
            return IngredientCandidates.select(matched, allergyFilter, excludeProductIds); // NOT_IN_CATALOG
        }
        CandidatesToJudge toJudge = CandidatesToJudge.of(ingredient.features(), ingredient.excludes());
        Map<Long, Integer> batches = toJudge.batchIndex(matched, FitJudgementPrompt.BATCH_SIZE);
        Set<Long> excluded = Set.copyOf(excludeProductIds);
        Predicate<IngredientCandidateRow> usable = p -> p.isInStock() && !excluded.contains(p.getId())
                && allergyFilter.judge(p.getId(), p.getAllergy(), p.getRawMaterials()) == AllergyVerdict.ABSENT;
        Map<Long, FitGrade> grades = fitJudgementService.findGrades(ingredient);
        IngredientCandidates result = null;
        for (int calls = 0; ; calls++) {
            if (!grades.isEmpty()) {
                result = IngredientCandidates.select(matched, grades, batches, allergyFilter, excludeProductIds);
            }
            List<IngredientCandidateRow> batch = toJudge.nextBatch(matched, grades.keySet(), FitJudgementPrompt.BATCH_SIZE, usable);
            boolean earlierBatchLeft = !batch.isEmpty() && (result == null || result.status() != CandidateStatus.AVAILABLE
                    || batches.get(batch.getFirst().getId()) < result.firstBatch());
            if (!earlierBatchLeft || calls == MAX_JUDGE_CALLS_PER_REQUEST) {
                return result != null ? result : IngredientCandidates.select(matched, Map.of(), allergyFilter, excludeProductIds);
            }
            grades = fitJudgementService.judge(ingredient, batch);
        }
    }

    /**
     * 검색 단계만 (판정·거르기 전). 측정 프로브도 이걸 부른다 — 서비스와 같은 검색으로 채점하려고.
     *
     * <ul>
     *   <li>검색어가 없으면: 소분류 전체 (소분류도 없으면 우리가 안 파는 재료 → 빈 목록)</li>
     *   <li>검색어가 있으면: 고른 소분류 + 기타가공품에서 찾고, 0개이거나 소분류가 비었으면
     *       재료로 안 쓰는 소분류만 빼고 전체에서 다시 찾는다 (측정 6-2-18: 소분류를 비우거나 엉뚱하게 골라 파는 재료를 못 찾음)</li>
     * </ul>
     */
    List<IngredientCandidateRow> findMatched(List<Long> categoryIds, List<String> keywords) {
        List<String> escaped = keywords.stream()
                .map(k -> k.replaceAll("\\s+", ""))
                .filter(k -> !k.isEmpty())
                .distinct()
                .map(LikeEscaper::escape)
                .toList();
        List<Long> chosen = categoryIds.stream().distinct().toList();
        if (escaped.isEmpty()) {
            return chosen.isEmpty() ? List.of() : productMapper.findIngredientCandidates(chosen, List.of());
        }
        if (!chosen.isEmpty()) {
            List<Long> searchIn = new ArrayList<>(chosen);
            if (!searchIn.contains(ETC_PROCESSED_CATEGORY_ID)) {
                searchIn.add(ETC_PROCESSED_CATEGORY_ID);
            }
            List<IngredientCandidateRow> found = productMapper.findIngredientCandidates(searchIn, escaped);
            if (!found.isEmpty()) {
                return found;
            }
        }
        return productMapper.findIngredientCandidatesOutside(NOT_INGREDIENT_CATEGORY_IDS, escaped);
    }
}
