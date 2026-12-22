package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.controller.dto.request.SubstitutesRequest;
import com.sonchae.aicart.controller.dto.response.SubstituteProductResponse;
import com.sonchae.aicart.controller.dto.response.SubstitutesResponse;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.domain.AppliedAllergies;
import com.sonchae.aicart.domain.MenuFitJudgement;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.Substitute;
import com.sonchae.aicart.domain.SubstituteProduct;
import com.sonchae.aicart.llm.AiCartLlmClient;
import com.sonchae.aicart.llm.LlmReply;
import com.sonchae.aicart.llm.MenuFitPrompt;
import com.sonchae.aicart.llm.MenuIngredientPrompt;
import com.sonchae.aicart.llm.SubstitutePrompt;
import com.sonchae.aicart.mapper.AiCartMapper;
import com.sonchae.aicart.mapper.dto.SubstituteProductRow;
import com.sonchae.global.util.LikeEscaper;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * ②' 대신할 상품. 상품명에 메뉴 이름이 든 상품(코드가 좁힌다)을 먼저 메뉴 적합 확인(이 메뉴인가)으로 거르고,
 * 맞는 상품마다 어떤 재료 칸을 대신하는지 LLM 이 판단하고 저장한다. 다른 음식은 대신할 상품 판정에 가지 않으니 재료를 덮지 못한다.
 * 메뉴마다 처음 한 번만 부르고, 그 뒤엔 저장본을 공용으로 쓴다 (트랜잭션 밖에서 조율).
 * 재고·알레르기는 보지 않는다 — 판정은 사용자와 관계없고, 거르기는 보여줄 때 한다.
 */
@Service
public class SubstituteService {

    /** 이름이 짧은 순으로 이만큼만 본다 (떡볶이처럼 이름이 든 상품이 많은 메뉴의 비용 상한, 3번 호출) */
    static final int MAX_PRODUCTS = 90;
    /**
     * 완제품·양념·믹스가 있는 소분류: 즉석·냉동 간편식(401), 카레·소스·드레싱(501), 장류(502), 기타가공품(1101).
     * V2__create_category.sql 의 고정 id. 기타가공품에는 케익믹스·떡볶이 떡처럼 재료 여럿을 대신하는 상품이 있다
     * (2026-12-22: 바닐라케익믹스가 여기서 빠져 케이크의 바닐라향 칸에 낱개로 담겼다).
     * 여기에 이 메뉴 필수 재료의 소분류를 더한다 — 재료 묶음(부대찌개모듬햄 → 햄·소시지 소분류)은 재료 쪽 소분류에 있다.
     * 라면·과자처럼 이름만 겹치는 다른 음식을 판정에 보내지 않으려는 것 (측정 6-2-14: 157 → 115개, 정답표 대신할 상품 0개 빠짐).
     */
    private static final List<Long> MEAL_AND_SAUCE_CATEGORY_IDS = List.of(401L, 501L, 502L, 1101L);

    private final AiCartLlmClient llmClient;
    private final AiCartMapper aiCartMapper;
    private final ProductMapper productMapper;
    private final AiCartResultStore store;
    private final MenuIngredientService menuIngredientService;
    private final AiCartAllergyService aiCartAllergyService;
    private final String system;
    private final String menuFitSystem;

    public SubstituteService(AiCartLlmClient llmClient, AiCartMapper aiCartMapper, ProductMapper productMapper,
                             AiCartResultStore store, MenuIngredientService menuIngredientService,
                             AiCartAllergyService aiCartAllergyService) {
        this.aiCartAllergyService = aiCartAllergyService;
        this.llmClient = llmClient;
        this.aiCartMapper = aiCartMapper;
        this.productMapper = productMapper;
        this.store = store;
        this.menuIngredientService = menuIngredientService;
        this.system = MenuIngredientService.read(SubstitutePrompt.TEMPLATE);
        this.menuFitSystem = MenuIngredientService.read(MenuFitPrompt.TEMPLATE);
    }

    /**
     * 화면용: 완제품(맞음 먼저 → 이름 짧은 순)과 일부(맞음 먼저 → 대신하는 칸 많은 순 → 이름 짧은 순). 애매는 맞음 뒤에 온다. 처음이면 판정한다 (LLM, 수 초).
     * 재고 0, 알레르기가 든 상품, 알레르기가 있는데 표시가 없는 상품(확인 필요, 수만 알려줌)은 뺀다 — 재료 후보와 같은 규칙.
     * 트랜잭션을 걸지 않는다 — LLM 판정이 끼어 있고, 읽기·쓰기는 각각 짧게 연다.
     */
    public SubstitutesResponse getSubstitutes(Long userId, SubstitutesRequest request) {
        AppliedAllergies allergies = aiCartAllergyService.resolve(userId, request.allergies());
        List<MenuIngredient> ingredients = menuIngredientService.resolve(request.menu());
        List<SubstituteProduct> substitutes = resolve(request.menu(), ingredients);
        if (substitutes.isEmpty()) {
            return SubstitutesResponse.of(allergies, 0, List.of(), List.of());
        }
        Usable usable = usable(substitutes, allergies.filter());
        Map<Long, IngredientCandidateRow> safe = usable.safe();
        int unconfirmed = usable.unconfirmed();
        Map<Long, String> names = ingredients.stream().collect(Collectors.toMap(MenuIngredient::id, MenuIngredient::ingredient));

        // resolve 가 맞음 먼저 → 이름 짧은 순이므로 완제품은 그대로
        List<SubstituteProductResponse> readyMeals = substitutes.stream()
                .filter(s -> s.kind() == SubstituteKind.READY_MEAL && safe.containsKey(s.productId()))
                .map(s -> SubstituteProductResponse.of(s, safe.get(s.productId()), names))
                .toList();
        // 일부는 맞음 먼저 → 대신하는 칸 많은 순 → 이름 짧은 순 (안정 정렬)
        List<SubstituteProductResponse> partials = substitutes.stream()
                .filter(s -> s.kind() == SubstituteKind.PARTIAL && safe.containsKey(s.productId()))
                .sorted(Comparator.comparing(SubstituteProduct::menuFit)
                        .thenComparing(Comparator.comparingInt((SubstituteProduct s) -> s.coveredIngredientIds().size()).reversed()))
                .map(s -> SubstituteProductResponse.of(s, safe.get(s.productId()), names))
                .toList();
        return SubstitutesResponse.of(allergies, unconfirmed, readyMeals, partials);
    }

    /**
     * 칸 채우기·고정용: 쓸 수 있는 완제품·일부 (재고 있고, 알레르기가 표시로 없다고 확인된 상품). 맞음 먼저 → 이름 짧은 순.
     * 화면용 {@link #getSubstitutes} 와 같은 거르기다. 처음이면 판정한다 (LLM).
     */
    public List<SubstituteProduct> findUsable(String menu, AllergyFilter allergyFilter) {
        List<SubstituteProduct> substitutes = resolve(menu);
        if (substitutes.isEmpty()) {
            return substitutes;
        }
        Map<Long, IngredientCandidateRow> safe = usable(substitutes, allergyFilter).safe();
        return substitutes.stream().filter(s -> safe.containsKey(s.productId())).toList();
    }

    /** 재고 0 과 알레르기가 든 상품을 빼고, 알레르기 표시가 없어 확인 못 한 상품은 수만 센다 (재료 후보와 같은 규칙) */
    private Usable usable(List<SubstituteProduct> substitutes, AllergyFilter allergyFilter) {
        Map<AllergyVerdict, List<IngredientCandidateRow>> byVerdict = productMapper.findCandidatesByIds(
                        substitutes.stream().map(SubstituteProduct::productId).toList()).stream()
                .filter(IngredientCandidateRow::isInStock)
                .collect(Collectors.groupingBy(p -> allergyFilter.judge(p.getId(), p.getAllergy(), p.getRawMaterials())));
        Map<Long, IngredientCandidateRow> safe = byVerdict.getOrDefault(AllergyVerdict.ABSENT, List.of()).stream()
                .collect(Collectors.toMap(IngredientCandidateRow::getId, Function.identity()));
        return new Usable(safe, byVerdict.getOrDefault(AllergyVerdict.UNCONFIRMED, List.of()).size());
    }

    private record Usable(Map<Long, IngredientCandidateRow> safe, int unconfirmed) {
    }

    /**
     * 이 메뉴에서 재료를 대신한다고 판정된 상품 (완제품·양념·재료 묶음). ② 재료 후보에서 뺀다 — 이런 상품은 ②' 가 맡는다.
     * 판정 전이면 여기서 판정한다: 재료 후보를 대신할 상품보다 먼저 불러도 결과가 같게 (부르는 순서에 기대지 않는다).
     */
    public Set<Long> findSubstituteProductIds(String menu) {
        return resolve(menu).stream().map(SubstituteProduct::productId).collect(Collectors.toUnmodifiableSet());
    }

    /** @return 대신할 수 있는 상품 (NONE 제외), 맞음 먼저 → 이름 짧은 순 */
    public List<SubstituteProduct> resolve(String menu) {
        return resolve(menu, menuIngredientService.resolve(menu));
    }

    /**
     * 메뉴 이름으로 찾아 판정한다. 대신하는 상품이 하나도 없으면 ① 이 낸 메뉴 검색어(같은 음식의 다른 이름·표기)를 더해
     * 한 번 넓혀 찾고, 새로 걸린 상품만 판정한다 (카레라이스 → 카레·커리, 측정 6-2-15). 그래도 없으면 없다.
     */
    private List<SubstituteProduct> resolve(String menu, List<MenuIngredient> ingredients) {
        String menuKey = MenuIngredientService.menuKey(menu);
        Set<Long> categoryIds = searchCategories(ingredients);
        List<SubstituteProduct> found = judgeAndSelect(menuKey, List.of(menuKey), categoryIds, ingredients);
        if (!found.isEmpty()) {
            return found;
        }
        List<String> words = new ArrayList<>(List.of(menuKey));
        store.findMenuKeywords(menuKey, MenuIngredientPrompt.VERSION).stream()
                .map(MenuIngredientService::menuKey)
                .filter(w -> !w.isEmpty() && !words.contains(w))
                .forEach(words::add);
        return words.size() == 1 ? found : judgeAndSelect(menuKey, words, categoryIds, ingredients);
    }

    /** 이름에 words 가 든 상품 중 이 메뉴인 것(맞음·애매)을 판정해 저장하고, 대신하는 상품만 맞음 먼저 → 이름 짧은 순으로 */
    private List<SubstituteProduct> judgeAndSelect(String menuKey, List<String> words, Set<Long> categoryIds,
                                                   List<MenuIngredient> ingredients) {
        List<SubstituteProductRow> found = aiCartMapper.findProductsNamedWith(
                words.stream().map(LikeEscaper::escape).toList(), categoryIds, MAX_PRODUCTS);
        Map<Long, MenuFitJudgement> fits = menuFits(menuKey, ingredients.getFirst().menuName(), found);
        List<SubstituteProductRow> products = found.stream().filter(p -> fits.get(p.getId()).fit().onMenu()).toList();

        Map<Long, Substitute> judged = store.findSubstitutes(menuKey, SubstitutePrompt.VERSION);
        List<SubstituteProductRow> toJudge = products.stream().filter(p -> !judged.containsKey(p.getId())).toList();
        for (List<SubstituteProductRow> batch : SubstitutePrompt.batches(toJudge)) {
            LlmReply reply = llmClient.complete("substitute", system,
                    SubstitutePrompt.user(ingredients.getFirst().menuName(), ingredients, batch), SubstitutePrompt.MAX_TOKENS);
            store.saveSubstitutes(menuKey, SubstitutePrompt.parse(reply.text(), batch, ingredients),
                    SubstitutePrompt.VERSION, llmClient.model());
        }

        Map<Long, Substitute> all = toJudge.isEmpty() ? judged : store.findSubstitutes(menuKey, SubstitutePrompt.VERSION);
        // 찾은 순서(이름 짧은 순)를 지키는 안정 정렬로 맞음만 앞세운다
        return products.stream()
                .filter(p -> all.containsKey(p.getId()) && all.get(p.getId()).substitutes())
                .map(p -> SubstituteProduct.of(p, all.get(p.getId()), fits.get(p.getId())))
                .sorted(Comparator.comparing(SubstituteProduct::menuFit))
                .toList();
    }

    /** 메뉴 적합 확인: 확인 안 한 상품만 묻고 저장한다. @return 넘긴 상품 전부의 id → 맞음 | 애매 | 아님 */
    private Map<Long, MenuFitJudgement> menuFits(String menuKey, String menuName, List<SubstituteProductRow> products) {
        Map<Long, MenuFitJudgement> checked = store.findMenuFits(menuKey, MenuFitPrompt.VERSION);
        List<SubstituteProductRow> toCheck = products.stream().filter(p -> !checked.containsKey(p.getId())).toList();
        for (List<SubstituteProductRow> batch : MenuFitPrompt.batches(toCheck)) {
            LlmReply reply = llmClient.complete("menu-fit", menuFitSystem, MenuFitPrompt.user(menuName, batch),
                    MenuFitPrompt.MAX_TOKENS);
            store.saveMenuFits(menuKey, MenuFitPrompt.parse(reply.text(), batch), MenuFitPrompt.VERSION, llmClient.model());
        }
        return toCheck.isEmpty() ? checked : store.findMenuFits(menuKey, MenuFitPrompt.VERSION);
    }

    /** 대신할 상품을 찾을 소분류: 완제품·양념 소분류 + 이 메뉴 필수 재료(취향·기본 조미료 제외)의 소분류 */
    static Set<Long> searchCategories(List<MenuIngredient> ingredients) {
        Set<Long> ids = new TreeSet<>(MEAL_AND_SAUCE_CATEGORY_IDS);
        ingredients.stream().filter(i -> !i.optional() && !i.basic()).forEach(i -> ids.addAll(i.categoryIds()));
        return ids;
    }
}
