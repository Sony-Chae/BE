package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.controller.dto.request.DraftCreateRequest;
import com.sonchae.aicart.controller.dto.request.DraftUpdateRequest;
import com.sonchae.aicart.controller.dto.response.DraftCreateResponse;
import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.domain.AllergyFilter;
import com.sonchae.aicart.domain.CoverCandidates;
import com.sonchae.aicart.domain.Draft;
import com.sonchae.aicart.domain.DraftChange;
import com.sonchae.aicart.domain.DraftItem;
import com.sonchae.aicart.domain.DraftResult;
import com.sonchae.aicart.domain.DraftSlot;
import com.sonchae.aicart.domain.DraftView;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.domain.PinnedItem;
import com.sonchae.aicart.domain.RequestInterpretation;
import com.sonchae.aicart.domain.SlotCover;
import com.sonchae.aicart.domain.SubstituteProduct;
import com.sonchae.aicart.service.AiCartDraftStore.MenuSeed;
import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary.Resolution;
import com.sonchae.allergen.service.UserAllergenService;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * AI 장바구니 초안: 만들기, 변경 적용 → 칸 채우기 다시 계산 → 저장 (docs/ai-cart-design.md "칸 채우기").
 * <p>
 * 트랜잭션을 걸지 않는다 — 재료 뽑기·판정 (LLM) 이 끼어 있다. 읽고 (버전 v) → 메모리에서 바꾸고 계산하고 →
 * {@link AiCartDraftStore#save} 가 버전 v 를 확인하며 한 트랜잭션으로 쓴다. 계산 중 실패하면 아무것도 쓰지 않는다.
 */
@Service
@RequiredArgsConstructor
public class AiCartDraftService {

    private final AiCartDraftStore draftStore;
    private final MenuIngredientService menuIngredientService;
    private final SubstituteService substituteService;
    private final IngredientCandidateService candidateService;
    private final FitJudgementService fitJudgementService;
    private final AiCartAllergyService allergyService;
    private final UserAllergenService userAllergenService;
    private final ProductMapper productMapper;
    private final AiCartDraftExecutor executor;
    private final AiCartDraftNotifier notifier;
    private final AiCartDraftResponder responder;
    private final RequestInterpretationService interpretationService;

    /**
     * 요청 문장을 해석해 (LLM, 문장마다 1번) 메뉴로 초안을 만든다. 문장에서 찾은 알레르기는 적용하지 않고 돌려준다
     * (선택 화면에 미리 체크만 하고, 사용자가 적용하면 SET_ALLERGIES).
     */
    public DraftCreateResponse createDraft(Long userId, DraftCreateRequest request) {
        RequestInterpretation interpretation = interpretationService.interpret(request.message());
        Long draftId = create(userId, interpretation.menus());
        return DraftCreateResponse.of(responder.respond(get(userId, draftId), List.of()),
                interpretation.allergens().stream().map(Allergen::getId).toList(), interpretation.unsupported());
    }

    public DraftResponse getDraft(Long userId, Long draftId) {
        return responder.respond(get(userId, draftId), List.of());
    }

    public DraftResponse updateDraft(Long userId, Long draftId, DraftUpdateRequest request) {
        DraftResult result = apply(userId, draftId, request.version(), request.toDraftChanges());
        return responder.respond(result.view(), result.removedPinnedProductIds());
    }

    /**
     * 준비 중 초안을 만들고 (메뉴 + 회원 알레르기를 "이 대화의 알레르기" 로 복사), 처음 계산을 백그라운드로 돌린다.
     * {@link AiCartDraftExecutor#readyWait()} 안에 끝나면 (이미 판정해 둔 메뉴) 작성 중 초안이 되고, 넘으면 준비 중인 채로
     * 돌려준 뒤 끝날 때 알린다. 기다리는 동안 실패하면 그 오류를 그대로 던진다 (초안은 실패 상태로 남는다).
     */
    public Long create(Long userId, List<String> menus) {
        Map<String, MenuSeed> seeds = new LinkedHashMap<>();
        for (String menu : menus) {
            String menuKey = MenuIngredientService.menuKey(menu);
            if (!menuKey.isEmpty() && !seeds.containsKey(menuKey)) {
                seeds.put(menuKey, MenuSeed.of(menuKey, menu.strip()));
            }
        }
        if (seeds.isEmpty()) {
            throw new GeneralException(AiCartErrorCode._NO_MENU);
        }
        Set<Long> allergenIds = Resolution.of(userAllergenService.findAllergens(userId)).allergenIds();
        Long draftId = draftStore.create(userId, allergenIds, List.copyOf(seeds.values()));
        String menuNames = seeds.values().stream().map(MenuSeed::menuName).collect(Collectors.joining("·"));

        CompletableFuture<Prepared> preparing = executor.supply(() -> prepare(draftId));
        try {
            Prepared prepared = preparing.get(executor.readyWait().toMillis(), TimeUnit.MILLISECONDS);
            if (prepared.failure() != null) {
                throw prepared.failure();
            }
        } catch (TimeoutException e) {
            notifyWhenDone(preparing, userId, draftId, menuNames);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            notifyWhenDone(preparing, userId, draftId, menuNames);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof RuntimeException cause ? cause : new GeneralException(AiCartErrorCode._LLM_UNAVAILABLE);
        }
        return draftId;
    }

    /**
     * 기다리지 못한 준비가 끝나면 알린다. 상태를 바꾼 쪽만 알린다: 그 사이 멈춘 준비로 정리돼 이미 실패 알림이 갔으면
     * (상태를 못 바꿨으면) 다시 알리지 않는다.
     */
    private void notifyWhenDone(CompletableFuture<Prepared> preparing, Long userId, Long draftId, String menuNames) {
        preparing.thenAccept(prepared -> {
            if (prepared.changed()) {
                notifier.notifyPrepared(userId, draftId, menuNames, prepared.failure() == null);
            }
        });
    }

    /**
     * 준비 결과. changed = 이 준비가 상태를 바꿨는가 (준비 중 → 작성 중 / 실패), failure = 실패 원인 (성공이면 null).
     * 예외 대신 값으로 돌려줘 기다린 요청은 원인을 그대로 던지고, 못 기다린 경우는 알림만 한다.
     */
    private record Prepared(boolean changed, RuntimeException failure) {

        static Prepared ready() {
            return new Prepared(true, null);
        }

        static Prepared failed(boolean changed, RuntimeException failure) {
            return new Prepared(changed, failure);
        }
    }

    /** 처음 계산: 메뉴마다 재료를 뽑아 (① LLM, 저장본이 있으면 그대로) 칸을 넣고, 칸 채우기를 한 뒤 작성 중으로 바꾼다. 실패는 던지지 않고 결과로 */
    private Prepared prepare(Long draftId) {
        try {
            Draft created = draftStore.loadForPreparing(draftId);
            Map<Long, List<MenuIngredient>> ingredientsOfMenu = new LinkedHashMap<>();
            created.menus().forEach(m -> ingredientsOfMenu.put(m.id(), menuIngredientService.resolve(m.menuName())));
            draftStore.insertSlots(ingredientsOfMenu);
            Draft draft = draftStore.loadForPreparing(draftId);
            recompute(draft);
            draftStore.saveAndMarkReady(draft);
            return Prepared.ready();
        } catch (RuntimeException e) {
            return Prepared.failed(draftStore.markFailed(draftId), e);
        }
    }

    /** 준비 중이면 메뉴 이름만, 실패면 상태만 보인다 */
    public DraftView get(Long userId, Long draftId) {
        Draft draft = draftStore.load(userId, draftId);
        return view(draft, draft.version());
    }

    /**
     * 변경을 순서대로 적용하고 다시 계산해 저장한다. 변경이 없으면 다시 계산만 한다.
     *
     * @param expectedVersion 화면·대화가 마지막으로 본 버전. 다르면 409
     */
    public DraftResult apply(Long userId, Long draftId, long expectedVersion, List<DraftChange> changes) {
        Draft draft = draftStore.load(userId, draftId);
        if (draft.status() != DraftStatus.DRAFTING) {
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        if (draft.version() != expectedVersion) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
        for (DraftChange change : changes) {
            switch (change) {
                case DraftChange.SetSlotState c -> draft.menuOfSlot(c.slotId()).setSlotState(c.slotId(), c.state());
                case DraftChange.SetReadyMealAllowed c -> draft.menu(c.draftMenuId()).setReadyMealAllowed(c.allowed());
                case DraftChange.Pin c -> pin(draft, c.slotId(), c.productId());
                case DraftChange.Unpin c -> draft.menuOfSlot(c.slotId()).unpin(c.slotId());
                case DraftChange.SetAllergies c -> draft.setAllergenIds(c.allergenIds());
            }
        }
        List<Long> removed = recompute(draft);
        draftStore.save(draft);
        return DraftResult.of(view(draft, draft.version() + 1), removed);
    }

    /**
     * 고정할 수 있는 상품: 이 메뉴의 쓸 수 있는 완제품·일부 (그 칸을 덮는 것) 이거나, 이 칸의 적합도 판정 후보 중 쓸 수 있는 것.
     * 그 외 (다른 칸의 상품, 알레르기·품절) 는 400 — 담는 상품이 어느 칸을 덮는지는 판정에서만 온다 (불변조건 2).
     */
    private void pin(Draft draft, Long slotId, Long productId) {
        Draft.Menu menu = draft.menuOfSlot(slotId);
        Draft.Slot slot = menu.slot(slotId);
        AllergyFilter filter = allergyService.filterOf(draft.allergenIds());

        Optional<SubstituteProduct> substitute = substituteService.findUsable(menu.menuName(), filter).stream()
                .filter(s -> s.productId().equals(productId))
                .findFirst();
        if (substitute.isPresent()) {
            Map<Long, Long> slotOfIngredient = slotOfIngredient(menu);
            List<Long> covers = substitute.get().coveredIngredientIds().stream()
                    .map(slotOfIngredient::get).filter(Objects::nonNull).distinct().toList();
            if (!covers.contains(slotId)) {
                throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
            }
            DraftItemKind kind = substitute.get().kind() == SubstituteKind.READY_MEAL ? DraftItemKind.READY_MEAL : DraftItemKind.PARTIAL;
            menu.pin(productId, kind, covers);
            return;
        }
        if (slot.menuIngredientId() == null) {
            throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        }
        MenuIngredient ingredient = menuIngredientService.get(slot.menuIngredientId());
        if (fitJudgementService.findGrades(ingredient).isEmpty()) {
            candidateService.findRecommendedProductId(slot.menuIngredientId(), filter); // 빈 칸만 판정해서 아직 안 본 칸이면 후보 화면과 같은 판정부터
        }
        FitGrade grade = fitJudgementService.findGrades(ingredient).get(productId);
        if (grade == null || !grade.isCandidate() || !usableProductIds(Set.of(productId), filter).contains(productId)) {
            throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        }
        menu.pin(productId, DraftItemKind.SINGLE, List.of(slotId));
    }

    /** 메뉴마다: 못 쓰게 된 고정 상품을 빼고, 칸 채우기로 나머지를 다시 담는다. @return 뺀 고정 상품 */
    private List<Long> recompute(Draft draft) {
        AllergyFilter filter = allergyService.filterOf(draft.allergenIds());
        List<Long> removed = new ArrayList<>();
        for (Draft.Menu menu : draft.menus()) {
            List<SubstituteProduct> substitutes = substituteService.findUsable(menu.menuName(), filter);
            Set<Long> usableSubstitutes = substitutes.stream().map(SubstituteProduct::productId).collect(Collectors.toSet());
            List<DraftItem> pinned = menu.pinnedItems();
            Set<Long> usableSingles = usableProductIds(pinned.stream()
                    .filter(i -> i.kind() == DraftItemKind.SINGLE).map(DraftItem::productId).collect(Collectors.toSet()), filter);
            for (DraftItem item : pinned) {
                boolean usable = item.kind() == DraftItemKind.SINGLE
                        ? usableSingles.contains(item.productId()) : usableSubstitutes.contains(item.productId());
                if (!usable) {
                    menu.dropPinned(item.productId());
                    removed.add(item.productId());
                }
            }

            List<PinnedItem> fixed = menu.pinnedItems().stream()
                    .map(i -> PinnedItem.of(i.productId(), Set.copyOf(i.slotIds()))).toList();
            List<DraftSlot> slots = menu.slots().stream().map(Draft.Slot::toDraftSlot).toList();
            CoverCandidates candidates = coverJudgingOnlyNeeded(slots, menu.readyMealAllowed(), fixed, autoSubstitutes(substitutes), filter);
            SlotCover.Result result = candidates.solve();
            Set<Long> fixedIds = fixed.stream().map(PinnedItem::productId).collect(Collectors.toSet());
            menu.replaceComputed(result.chosen().stream()
                    .filter(o -> !fixedIds.contains(o.productId()))
                    .map(o -> DraftItem.of(o.productId(), candidates.kindOf(o.productId()), false, 1,
                            menu.slots().stream().map(Draft.Slot::id).filter(o.coveredSlotIds()::contains).toList()))
                    .toList());
        }
        return removed;
    }

    /** 칸 채우기에 쓸 대신할 상품: 맞음이 하나라도 있으면 맞음만, 없으면 애매까지. 고정은 애매도 된다 (사용자가 고른 것) */
    private static List<SubstituteProduct> autoSubstitutes(List<SubstituteProduct> substitutes) {
        List<SubstituteProduct> exact = substitutes.stream().filter(s -> s.menuFit() == MenuFit.MATCH).toList();
        return exact.isEmpty() ? substitutes : exact;
    }

    /**
     * 빈 칸만 판정한다 (단일 재료 판정이 칸마다 LLM 호출이라). 아직 판정 안 한 칸은 "단일 상품이 있다" 고 가정한 자리표시 후보를 넣고
     * 풀어 본다. 답이 자리표시를 쓰면 그 칸만 판정해 진짜 추천 상품 (없으면 후보 없음) 으로 바꾸고 다시 푼다. 답에 자리표시가
     * 없으면 끝. 가정은 낙관적이라 (판정하면 후보가 같거나 줄 뿐) 끝난 답은 모든 칸을 판정했을 때와 상품 수가 같다.
     * 예외: 판정 전에는 한 상품이 두 칸의 기본인지 몰라 따로 센다. 완제품이 있으면 단일 재료 판정은 0번.
     */
    private CoverCandidates coverJudgingOnlyNeeded(List<DraftSlot> slots, boolean readyMealAllowed, List<PinnedItem> fixed,
                                                   List<SubstituteProduct> substitutes, AllergyFilter filter) {
        Map<Long, Long> judged = new HashMap<>();   // 판정 칸 id → 추천 상품 (없으면 null)
        while (true) {
            Map<Long, Long> defaults = new HashMap<>();
            for (DraftSlot slot : slots) {
                Long ingredientId = slot.menuIngredientId();
                if (!slot.state().toCover() || ingredientId == null) {
                    continue;
                }
                Long product = judged.containsKey(ingredientId) ? judged.get(ingredientId) : placeholder(ingredientId);
                if (product != null) {
                    defaults.put(ingredientId, product);
                }
            }
            CoverCandidates candidates = CoverCandidates.build(slots, readyMealAllowed, fixed, substitutes, defaults);
            List<Long> toJudge = candidates.solve().chosen().stream()
                    .map(SlotCover.Option::productId)
                    .filter(AiCartDraftService::isPlaceholder)
                    .map(p -> -p)
                    .toList();
            if (toJudge.isEmpty()) {
                return candidates;
            }
            toJudge.forEach(ingredientId -> judged.put(ingredientId,
                    candidateService.findRecommendedProductId(ingredientId, filter).orElse(null)));
        }
    }

    /** 자리표시 상품 id: 판정 칸 id 의 음수 (실제 상품 id 는 양수) */
    private static Long placeholder(Long menuIngredientId) {
        return -menuIngredientId;
    }

    private static boolean isPlaceholder(Long productId) {
        return productId < 0;
    }

    /** 재고가 있고 알레르기가 표시로 없다고 확인된 상품 (재료 후보·대신할 상품과 같은 규칙) */
    private Set<Long> usableProductIds(Set<Long> productIds, AllergyFilter filter) {
        if (productIds.isEmpty()) {
            return Set.of();
        }
        return productMapper.findCandidatesByIds(List.copyOf(productIds)).stream()
                .filter(IngredientCandidateRow::isInStock)
                .filter(p -> filter.judge(p.getId(), p.getAllergy(), p.getRawMaterials()) == AllergyVerdict.ABSENT)
                .map(IngredientCandidateRow::getId)
                .collect(Collectors.toSet());
    }

    private static Map<Long, Long> slotOfIngredient(Draft.Menu menu) {
        Map<Long, Long> map = new HashMap<>();
        menu.slots().forEach(s -> {
            if (s.menuIngredientId() != null) {
                map.put(s.menuIngredientId(), s.id());
            }
        });
        return map;
    }

    private DraftView view(Draft draft, long version) {
        Set<Long> productIds = new HashSet<>();
        draft.menus().forEach(m -> m.items().forEach(i -> productIds.add(i.productId())));
        Map<Long, String> names = draftStore.findProductNames(productIds);
        return DraftView.of(draft.id(), draft.status(), version, draft.allergenIds(),
                draft.menus().stream().map(m -> m.view(names)).toList());
    }
}
