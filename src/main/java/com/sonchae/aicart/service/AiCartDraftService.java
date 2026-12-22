package com.sonchae.aicart.service;

import com.sonchae.aicart.domain.Calories;
import com.sonchae.aicart.domain.ChatPlan;
import com.sonchae.aicart.constants.AllergyVerdict;
import com.sonchae.aicart.constants.DraftItemKind;
import com.sonchae.aicart.constants.DraftRemovalReason;
import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.FitGrade;
import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.constants.SlotState;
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
import com.sonchae.aicart.domain.DraftRemoval;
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
import java.util.LinkedHashSet;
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
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * AI 장바구니 초안: 만들기, 변경 적용 → 칸 채우기 다시 계산 → 저장 (docs/ai-cart-design.md "칸 채우기").
 * <p>
 * 트랜잭션을 걸지 않는다 — 재료 뽑기·판정 (LLM) 이 끼어 있다. 읽고 (버전 v) → 메모리에서 바꾸고 계산하고 →
 * {@link AiCartDraftStore#save} 가 버전 v 를 확인하며 한 트랜잭션으로 쓴다. 계산 중 실패하면 아무것도 쓰지 않는다.
 */
@Slf4j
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
    private final com.sonchae.allergen.service.UserDietService userDietService;
    private final ProductMapper productMapper;
    private final AiCartDraftExecutor executor;
    private final AiCartDraftNotifier notifier;
    private final AiCartDraftResponder responder;
    private final RequestInterpretationService interpretationService;
    private final ChatActionService chatActionService;

    /**
     * 요청 문장을 해석해 (LLM, 문장마다 1번) 메뉴로 초안을 만든다. 문장에서 찾은 알레르기는 적용하지 않고 돌려준다
     * (선택 화면에 미리 체크만 하고, 사용자가 적용하면 SET_ALLERGIES).
     */
    public DraftCreateResponse createDraft(Long userId, DraftCreateRequest request) {
        RequestInterpretation interpretation = interpretationService.interpret(request.message());
        // 조건이 있으면 조건 조각이 아니라 사용자 말 전체로 동작을 고른다 (조각만 주면 "들어간" 을 빼기로 읽기도 한다)
        String conditions = interpretation.conditions().isBlank() ? "" : request.message();
        Long draftId = create(userId, interpretation.menus(), conditions);
        draftStore.saveRequestMessage(draftId, request.message());
        return DraftCreateResponse.of(responder.respond(get(userId, draftId), List.of()),
                interpretation.allergens().stream().map(Allergen::getId).toList(), interpretation.unsupported());
    }

    public DraftResponse getDraft(Long userId, Long draftId) {
        return responder.respond(get(userId, draftId), List.of()).withPaidOrderId(draftStore.findPaidOrderId(draftId));
    }

    /** 결제한 초안이면 409 (대화가 LLM 을 부르기 전에 먼저 막을 때 쓴다) */
    public void requireUnpaid(Long draftId) {
        draftStore.requireUnpaid(draftId);
    }

    public DraftResponse updateDraft(Long userId, Long draftId, DraftUpdateRequest request) {
        return updateDraft(userId, draftId, request.version(), request.toDraftChanges());
    }

    /** 화면 버튼(PATCH)과 대화가 같이 쓰는 바꾸기 입구 */
    public DraftResponse updateDraft(Long userId, Long draftId, long version, List<DraftChange> changes) {
        DraftResult result = apply(userId, draftId, version, changes);
        return responder.respond(result.view(), result.removedPinnedProductIds(), result.removals(), result.addedProductIds());
    }

    /**
     * 준비 중 초안을 만들고 (메뉴 + 회원 알레르기를 "이 대화의 알레르기" 로 복사), 처음 계산을 백그라운드로 돌린다.
     * {@link AiCartDraftExecutor#readyWait()} 안에 끝나면 (이미 판정해 둔 메뉴) 작성 중 초안이 되고, 넘으면 준비 중인 채로
     * 돌려준 뒤 끝날 때 알린다. 기다리는 동안 실패하면 그 오류를 그대로 던진다 (초안은 실패 상태로 남는다).
     */
    public Long create(Long userId, List<String> menus) {
        return create(userId, menus, "");
    }

    /** @param conditions 요리와 함께 말한 재료 조건 ("김치는 집에 있어"). 재료 목록이 나온 뒤 칸에 적용한다. 없으면 빈 문자열 */
    public Long create(Long userId, List<String> menus, String conditions) {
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
        Long draftId = draftStore.create(userId, allergenIds, userDietService.isLowCalorie(userId), List.copyOf(seeds.values()));
        String menuNames = seeds.values().stream().map(MenuSeed::menuName).collect(Collectors.joining("·"));

        CompletableFuture<Prepared> preparing = executor.supply(() -> prepare(draftId, conditions));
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
    private Prepared prepare(Long draftId, String conditions) {
        try {
            Draft created = draftStore.loadForPreparing(draftId);
            Map<Long, List<MenuIngredient>> ingredientsOfMenu = new LinkedHashMap<>();
            created.menus().forEach(m -> ingredientsOfMenu.put(m.id(), menuIngredientService.resolve(m.menuName())));
            draftStore.insertSlots(ingredientsOfMenu);
            Draft draft = applyConditions(draftStore.loadForPreparing(draftId), conditions);
            recompute(draft, false);
            draftStore.saveAndMarkReady(draft);
            return Prepared.ready();
        } catch (RuntimeException e) {
            return Prepared.failed(draftStore.markFailed(draftId), e);
        }
    }

    /**
     * 요리와 함께 말한 재료 조건을 칸에 적용한다 (대화와 같은 동작 고르기, LLM 1번). 조건이 없으면 부르지 않는다.
     * 조건 적용이 실패해도 장바구니는 꾸린다 (조건 없이) — 사용자는 장바구니에서 다시 뺄 수 있다.
     * 넣어 달라고 한 재료가 요리의 재료 목록에 없으면 칸을 더한다 (그래서 다시 읽은 초안을 돌려준다)
     */
    private Draft applyConditions(Draft loaded, String conditions) {
        if (conditions == null || conditions.isBlank()) {
            return loaded;
        }
        try {
            DraftView slots = view(loaded, loaded.version());
            ChatPlan plan = ChatPlan.ofConditions(slots, chatActionService.chooseForConditions(slots, conditions), conditions);
            Draft draft = addIngredients(loaded, plan.changes()) ? draftStore.loadForPreparing(loaded.id()) : loaded;
            for (DraftChange change : plan.changes()) {
                switch (change) {
                    case DraftChange.SetSlotState c -> draft.menuOfSlot(c.slotId()).setSlotState(c.slotId(), c.state());
                    case DraftChange.SetReadyMealAllowed c -> draft.menu(c.draftMenuId()).setReadyMealAllowed(c.allowed());
                    case DraftChange.SetLowCalorie c -> draft.setLowCalorie(c.lowCalorie());
                    default -> { }
                }
            }
            return draft;
        } catch (RuntimeException e) {
            log.warn("재료 조건을 적용하지 못함 draftId={}: {}", loaded.id(), e.getMessage());
            return draftStore.loadForPreparing(loaded.id()); // 칸을 더하다 멈췄을 수 있어 다시 읽는다
        }
    }

    /** 메뉴 하나에 더할 수 있는 재료 칸 수 (칸마다 LLM 판정이 붙는다) */
    private static final int MAX_SLOTS_PER_MENU = 40;

    /**
     * 재료 칸 더하기 ({@link DraftChange.AddIngredient}): 그 재료의 단서를 만들고 (LLM 1번, 저장본이 있으면 그대로) 칸을 넣는다.
     * 같은 이름의 칸이 이미 있으면 넘어간다. 칸은 바로 DB 에 넣으므로 부른 쪽이 초안을 다시 읽어야 한다.
     *
     * @return 칸을 하나라도 넣었으면 true
     */
    private boolean addIngredients(Draft draft, List<DraftChange> changes) {
        boolean added = false;
        Map<Long, Integer> addedOfMenu = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (DraftChange change : changes) {
            if (!(change instanceof DraftChange.AddIngredient c)) {
                continue;
            }
            Draft.Menu menu = draft.menu(c.draftMenuId());
            String name = ChatPlan.normalizeName(c.ingredient());
            int count = addedOfMenu.getOrDefault(menu.id(), 0);
            if (name.isEmpty() || menu.slots().stream().anyMatch(s -> ChatPlan.normalizeName(s.ingredient()).equals(name))
                    || !seen.add(menu.id() + ":" + name) || menu.slots().size() + count >= MAX_SLOTS_PER_MENU) {
                continue;
            }
            MenuIngredient ingredient = menuIngredientService.resolveExtra(menu.menuName(), c.ingredient());
            int lastSeq = menu.slots().stream().mapToInt(Draft.Slot::seq).max().orElse(0);
            draftStore.insertExtraSlot(menu.id(), ingredient, lastSeq + count + 1);
            addedOfMenu.put(menu.id(), count + 1);
            added = true;
        }
        return added;
    }

    /** 준비 중이면 메뉴 이름만, 실패면 상태만 보인다 */
    public DraftView get(Long userId, Long draftId) {
        Draft draft = draftStore.load(userId, draftId);
        return view(draft, draft.version());
    }

    /**
     * 변경을 순서대로 적용하고 다시 계산해 저장한다. 변경이 없으면 다시 계산만 한다.
     * <p>
     * 다시 계산은 <b>담긴 상품을 그대로 두고 비게 된 칸만 채운다</b> (2026-12-20, docs/ai-cart-plan.md 3절). 손대지 않은 상품이
     * 바뀌지 않게. 빠지는 것은 바꾸기로 지목한 칸의 상품, 안 담음·집에 있음으로 바꾼 칸만 덮던 상품, 알레르기·품절 상품뿐이다.
     * 완제품 켜기·끄기는 장바구니 구성을 바꾸라는 요청이라 고정 상품만 두고 전체를 다시 계산한다. 처음 추천으로 되돌리기는
     * 고정도 풀고 칸 상태를 처음 값으로 돌린 뒤 전체를 다시 계산한다 (알레르기·재고가 같으면 처음과 같은 답).
     *
     * @param expectedVersion 화면·대화가 마지막으로 본 버전. 다르면 409
     */
    public DraftResult apply(Long userId, Long draftId, long expectedVersion, List<DraftChange> changes) {
        Draft loaded = draftStore.load(userId, draftId);
        if (!loaded.status().editable()) { // 담은 뒤에도 고칠 수 있다. 저장하면 작성 중으로 돌아간다
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        draftStore.requireUnpaid(draftId);
        if (loaded.version() != expectedVersion) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
        // 재료 칸 더하기는 먼저 칸을 넣고 다시 읽는다. 새 칸은 담는 칸이라 아래 다시 계산이 그 재료의 상품으로 채운다
        Draft draft = addIngredients(loaded, changes) ? draftStore.load(userId, draftId) : loaded;
        // 열량 낮게를 실제로 바꾸면 고르는 기준이 달라지니 처음부터 다시 고른다 (직접 고른 상품·칸 상태는 그대로)
        boolean rebuild = changes.stream().anyMatch(c -> c instanceof DraftChange.SetReadyMealAllowed || c instanceof DraftChange.ResetMenu
                || c instanceof DraftChange.SetLowCalorie l && l.lowCalorie() != draft.lowCalorie());
        Map<Long, Map<Long, DraftItem>> before = itemsOfMenus(draft);
        Map<Long, DraftRemovalReason> reasons = new HashMap<>();
        for (DraftChange change : changes) {
            Map<Long, Map<Long, DraftItem>> beforeChange = itemsOfMenus(draft);
            switch (change) {
                case DraftChange.SetSlotState c -> draft.menuOfSlot(c.slotId()).setSlotState(c.slotId(), c.state());
                case DraftChange.SetReadyMealAllowed c -> setReadyMealAllowed(draft, c.draftMenuId(), c.allowed());
                case DraftChange.Pin c -> {
                    if (c.confirmUnlabeled()) {
                        draft.confirmProduct(c.productId()); // 거르기에 먼저 넣어야 고정 검사·칸 채우기가 이 상품을 쓴다
                    }
                    pin(draft, c.slotId(), c.productId());
                }
                case DraftChange.Unpin c -> draft.menuOfSlot(c.slotId()).unpin(c.slotId());
                case DraftChange.RemoveItem c -> draft.menuOfItem(c.productId()).removeItem(c.productId());
                case DraftChange.AddReadyMeal c -> addReadyMeal(draft, c.draftMenuId(), c.productId());
                case DraftChange.ResetMenu c -> draft.menu(c.draftMenuId()).reset();
                case DraftChange.SetAllergies c -> draft.setAllergenIds(c.allergenIds());
                case DraftChange.SetLowCalorie c -> draft.setLowCalorie(c.lowCalorie());
                case DraftChange.AddIngredient c -> { } // 위에서 칸을 넣었다
            }
            DraftRemovalReason reason = switch (change) {
                case DraftChange.Pin c -> DraftRemovalReason.SWAPPED;
                case DraftChange.ResetMenu c -> DraftRemovalReason.REBUILT;
                case DraftChange.SetReadyMealAllowed c -> DraftRemovalReason.REBUILT;
                case DraftChange.SetLowCalorie c -> DraftRemovalReason.REBUILT;
                default -> DraftRemovalReason.REQUESTED;
            };
            removedBetween(beforeChange, itemsOfMenus(draft)).forEach(id -> reasons.putIfAbsent(id, reason));
        }
        recompute(draft, !rebuild).forEach(reasons::putIfAbsent);
        draftStore.save(draft);
        Map<Long, Map<Long, DraftItem>> after = itemsOfMenus(draft);
        List<DraftRemoval> removals = new ArrayList<>();
        before.forEach((menuId, items) -> items.values().stream()
                .filter(i -> !after.getOrDefault(menuId, Map.of()).containsKey(i.productId()))
                .forEach(i -> removals.add(DraftRemoval.of(menuId, i.productId(), i.pinned(),
                        reasons.getOrDefault(i.productId(), DraftRemovalReason.REBUILT)))));
        List<Long> added = new ArrayList<>();
        after.forEach((menuId, items) -> items.keySet().stream()
                .filter(id -> !before.getOrDefault(menuId, Map.of()).containsKey(id)).forEach(added::add));
        return DraftResult.of(view(draft, draft.version() + 1), removals, added);
    }

    /**
     * 완제품 켜기·끄기. 완제품은 자동으로 담지 않으므로 (2026-12-21) 값만 바꾼다. 이어지는 전체 다시 계산이
     * 예전에 자동으로 담긴 완제품을 묶음·낱개로 바꾼다
     */
    private void setReadyMealAllowed(Draft draft, Long draftMenuId, boolean allowed) {
        draft.menu(draftMenuId).setReadyMealAllowed(allowed);
    }

    /** 완제품을 재료와 따로 더 담는다. 이 메뉴의 쓸 수 있는 (재고·알레르기) 완제품이 아니면 400 */
    private void addReadyMeal(Draft draft, Long draftMenuId, Long productId) {
        Draft.Menu menu = draft.menu(draftMenuId);
        boolean usable = substituteService.findUsable(menu.menuName(), allergyService.filterOf(draft)).stream()
                .anyMatch(s -> s.kind() == SubstituteKind.READY_MEAL && s.productId().equals(productId));
        if (!usable) {
            throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        }
        menu.addReadyMeal(productId);
    }

    /** 메뉴 id → (상품 id → 담긴 상품) */
    private static Map<Long, Map<Long, DraftItem>> itemsOfMenus(Draft draft) {
        Map<Long, Map<Long, DraftItem>> result = new LinkedHashMap<>();
        draft.menus().forEach(m -> {
            Map<Long, DraftItem> items = new LinkedHashMap<>();
            m.items().forEach(i -> items.put(i.productId(), i));
            result.put(m.id(), items);
        });
        return result;
    }

    private static List<Long> removedBetween(Map<Long, Map<Long, DraftItem>> before, Map<Long, Map<Long, DraftItem>> after) {
        List<Long> removed = new ArrayList<>();
        before.forEach((menuId, items) -> items.keySet().stream()
                .filter(id -> !after.getOrDefault(menuId, Map.of()).containsKey(id)).forEach(removed::add));
        return removed;

    }

    /**
     * 고정할 수 있는 상품: 이 메뉴의 쓸 수 있는 완제품·일부 (그 칸을 덮는 것) 이거나, 이 칸의 적합도 판정 후보 중 쓸 수 있는 것.
     * 그 외 (다른 칸의 상품, 알레르기·품절) 는 400 — 담는 상품이 어느 칸을 덮는지는 판정에서만 온다 (불변조건 2).
     */
    /**
     * 이 칸을 고른 상품으로 바꾼다. 원래 상품은 빠지고, 원래 상품이 덮던 칸 중 새 상품이 덮지 않는 칸은 채우지 않고
     * 빠진 재료(안 담음)로 둔다 (2026-12-20: 화면이 바꾸기 전에 "무엇이 빠지는지" 묻고, 필요하면 사용자가 다시 담는다).
     */
    private void pin(Draft draft, Long slotId, Long productId) {
        Draft.Menu menu = draft.menuOfSlot(slotId);
        List<DraftItem> before = menu.items();
        pinOnly(draft, menu, slotId, productId);
        Set<Long> remaining = menu.items().stream().map(DraftItem::productId).collect(Collectors.toSet());
        menu.offIfUncovered(before.stream().filter(i -> !remaining.contains(i.productId()))
                .flatMap(i -> i.slotIds().stream()).collect(Collectors.toCollection(LinkedHashSet::new)));
    }

    private void pinOnly(Draft draft, Draft.Menu menu, Long slotId, Long productId) {
        Draft.Slot slot = menu.slot(slotId);
        AllergyFilter filter = allergyService.filterOf(draft);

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
            menu.dropComputedCovering(slotId);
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
        menu.dropComputedCovering(slotId);
        menu.pin(productId, DraftItemKind.SINGLE, List.of(slotId));
    }

    /**
     * 메뉴마다: 못 쓰게 된 고정 상품을 빼고, 칸 채우기로 나머지를 담는다.
     *
     * @param keepComputed true 면 계산해 담아 둔 상품도 고정처럼 두고 빈 칸만 채운다. 단 알레르기·품절, 덮던 칸이 모두 안 담음·집에 있음이
     *                     된 상품, 직접 칸을 품은 대신할 상품은 뺀다. false 면 고정 상품만 두고 처음부터 (처음 만들기·완제품 켜기·끄기)
     * @return 다시 계산하며 뺀 상품과 이유 (알레르기·품절, 원하지 않게 된 칸, 직접 칸)
     */
    private Map<Long, DraftRemovalReason> recompute(Draft draft, boolean keepComputed) {
        AllergyFilter filter = allergyService.filterOf(draft);
        Map<Long, DraftRemovalReason> removed = new HashMap<>();
        for (Draft.Menu menu : draft.menus()) {
            List<SubstituteProduct> substitutes = substituteService.findUsable(menu.menuName(), filter);
            Set<Long> usableSubstitutes = substitutes.stream().map(SubstituteProduct::productId).collect(Collectors.toSet());
            Set<Long> usableSingles = usableProductIds(menu.items().stream()
                    .filter(i -> i.kind() == DraftItemKind.SINGLE).map(DraftItem::productId).collect(Collectors.toSet()), filter);
            List<Long> unusable = menu.items().stream().filter(i -> !usable(i, usableSingles, usableSubstitutes))
                    .map(DraftItem::productId).toList();
            removed.putAll(unavailableReasons(unusable, filter));
            for (DraftItem item : menu.pinnedItems()) {
                if (unusable.contains(item.productId())) {
                    menu.dropPinned(item.productId());
                }
            }
            // 사용자가 빼 달라고 한 재료를 대신하거나 그 재료가 든 완제품·묶음은 쓰지 않는다 (직접 고른 상품은 둔다)
            Set<Long> withExcluded = withExcluded(menu, substitutes);
            List<DraftItem> kept = new ArrayList<>();
            if (keepComputed) {
                for (DraftItem item : menu.items()) {
                    if (item.pinned() || unusable.contains(item.productId())) {
                        continue;
                    }
                    DraftRemovalReason notWanted = withExcluded.contains(item.productId()) && item.kind() != DraftItemKind.SINGLE
                            ? DraftRemovalReason.REQUESTED : notWanted(menu, item);
                    if (notWanted == null) {
                        kept.add(item);
                    } else {
                        removed.put(item.productId(), notWanted);
                    }
                }
            }

            List<PinnedItem> fixed = new ArrayList<>();
            // 따로 더 담은 완제품은 칸을 덮지 않아 칸 채우기에 넣지 않는다
            menu.pinnedItems().stream().filter(i -> !i.slotIds().isEmpty())
                    .forEach(i -> fixed.add(PinnedItem.of(i.productId(), Set.copyOf(i.slotIds()))));
            kept.forEach(i -> fixed.add(PinnedItem.of(i.productId(), Set.copyOf(i.slotIds()))));
            List<DraftSlot> slots = menu.slots().stream().map(Draft.Slot::toDraftSlot).toList();
            // 완제품은 자동으로 담지 않는다 (2026-12-21): 묶음 → 낱개 순으로만 꾸리고, 완제품은 사용자가 [완제품 보기] 에서 더 담는다.
            // 빈 칸 채우기에는 묶음도 쓰지 않고 그 재료의 상품만 쓴다 — 재료 하나를 다시 담았는데 묶음이 담기거나,
            // 재료별로 바꾼 묶음이 남은 칸을 채우려고 다시 담기지 않게. 그 재료의 상품이 없으면 "못 찾음" 으로 둔다.
            // 묶음은 처음 만들기·처음 추천으로 되돌리기 (전체 다시 계산) 때만
            boolean readyMeal = false;
            List<SubstituteProduct> usableForFill = keepComputed ? List.of()
                    : autoSubstitutes(substitutes.stream().filter(s -> !withExcluded.contains(s.productId())).toList());
            CoverCandidates candidates = coverJudgingOnlyNeeded(slots, readyMeal, fixed,
                    draft.lowCalorie() ? lowerCalorieFirst(usableForFill) : usableForFill, filter, draft.lowCalorie());
            SlotCover.Result result = candidates.solve();
            Set<Long> fixedIds = fixed.stream().map(PinnedItem::productId).collect(Collectors.toSet());
            List<DraftItem> computed = new ArrayList<>(kept);
            result.chosen().stream()
                    .filter(o -> !fixedIds.contains(o.productId()))
                    .map(o -> DraftItem.of(o.productId(), candidates.kindOf(o.productId()), false, 1,
                            menu.slots().stream().map(Draft.Slot::id).filter(o.coveredSlotIds()::contains).toList()))
                    .forEach(computed::add);
            menu.replaceComputed(computed);
        }
        return removed;
    }

    /** 사용자가 빼 달라고 한 재료 (EXCLUDED 칸) 를 대신하거나 그 재료가 든 완제품·묶음 */
    private static Set<Long> withExcluded(Draft.Menu menu, List<SubstituteProduct> substitutes) {
        Set<Long> excluded = menu.slots().stream()
                .filter(s -> s.state() == SlotState.EXCLUDED && s.menuIngredientId() != null)
                .map(Draft.Slot::menuIngredientId).collect(Collectors.toSet());
        if (excluded.isEmpty()) {
            return Set.of();
        }
        return substitutes.stream()
                .filter(s -> s.coveredIngredientIds().stream().anyMatch(excluded::contains)
                        || s.containedIngredientIds().stream().anyMatch(excluded::contains))
                .map(SubstituteProduct::productId).collect(Collectors.toSet());
    }

    private static boolean usable(DraftItem item, Set<Long> usableSingles, Set<Long> usableSubstitutes) {
        return item.kind() == DraftItemKind.SINGLE ? usableSingles.contains(item.productId()) : usableSubstitutes.contains(item.productId());
    }

    /**
     * 계산해 담아 둔 상품을 뺄 이유. 덮는 칸이 모두 안 담음·집에 있음이면 REQUESTED, 대신할 상품이 직접 칸을 품으면 DIY, 남기면 null
     */
    private static DraftRemovalReason notWanted(Draft.Menu menu, DraftItem item) {
        List<SlotState> states = item.slotIds().stream().map(id -> menu.slot(id).state()).toList();
        if (states.stream().noneMatch(st -> st.toCover() || st == SlotState.PINNED)) {
            return DraftRemovalReason.REQUESTED;
        }
        if (item.kind() != DraftItemKind.SINGLE && states.contains(SlotState.DIY)) {
            return DraftRemovalReason.DIY;
        }
        return null;
    }

    /**
     * 못 쓰게 된 상품의 이유: 품절 → 알레르기 들어 있음 → 표시가 없어 확인 필요 (앞이 먼저).
     * 셋 다 아니면 (대신할 상품 판정이 바뀌어 빠진 경우) 이유를 말하지 않는다
     */
    private Map<Long, DraftRemovalReason> unavailableReasons(List<Long> productIds, AllergyFilter filter) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, DraftRemovalReason> reasons = new HashMap<>();
        for (IngredientCandidateRow p : productMapper.findCandidatesByIds(productIds)) {
            AllergyVerdict verdict = filter.judge(p.getId(), p.getAllergy(), p.getRawMaterials());
            if (!p.isInStock()) {
                reasons.put(p.getId(), DraftRemovalReason.OUT_OF_STOCK);
            } else if (verdict == AllergyVerdict.PRESENT) {
                reasons.put(p.getId(), DraftRemovalReason.ALLERGY);
            } else if (verdict == AllergyVerdict.UNCONFIRMED) {
                reasons.put(p.getId(), DraftRemovalReason.UNCONFIRMED);
            }
        }
        return reasons;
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
                                                   List<SubstituteProduct> substitutes, AllergyFilter filter, boolean lowCalorie) {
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
                    candidateService.findRecommendedProductId(ingredientId, filter, lowCalorie).orElse(null)));
        }
    }

    /**
     * 열량 낮게: 같은 재료들을 맡고 메뉴 적합도도 같은 묶음끼리만 100g당 열량이 낮은 쪽을 앞세운다 (열량이 둘 다 있을 때만).
     * 맡는 재료가 다른 묶음이나 묶음 대 낱개는 견주지 않는다
     */
    private List<SubstituteProduct> lowerCalorieFirst(List<SubstituteProduct> substitutes) {
        if (substitutes.size() < 2) {
            return substitutes;
        }
        Map<Long, Integer> kcal = new HashMap<>();
        productMapper.findCandidatesByIds(substitutes.stream().map(SubstituteProduct::productId).toList())
                .forEach(p -> kcal.put(p.getId(), p.getKcalPer100()));
        Map<List<Object>, List<SubstituteProduct>> groups = new LinkedHashMap<>();
        substitutes.forEach(s -> groups.computeIfAbsent(sameCover(s), k -> new ArrayList<>()).add(s));
        Map<List<Object>, java.util.Iterator<SubstituteProduct>> reordered = new HashMap<>();
        groups.forEach((key, group) -> reordered.put(key, Calories.preferLower(group, s -> kcal.get(s.productId())).iterator()));
        return substitutes.stream().map(s -> reordered.get(sameCover(s)).next()).toList();
    }

    private static List<Object> sameCover(SubstituteProduct substitute) {
        return List.of(substitute.kind(), substitute.menuFit(), Set.copyOf(substitute.coveredIngredientIds()));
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
        // 저장한 뒤의 모습 (버전이 읽을 때와 다르다) 이면, 담은 초안은 작성 중으로 돌아가 있다
        DraftStatus status = draft.status() == DraftStatus.COMMITTED && version != draft.version() ? DraftStatus.DRAFTING : draft.status();
        return DraftView.of(draft.id(), status, version, draft.allergenIds(), draft.lowCalorie(),
                draft.menus().stream().map(m -> m.view(names)).toList());
    }
}
