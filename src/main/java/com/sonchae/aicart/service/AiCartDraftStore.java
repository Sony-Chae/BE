package com.sonchae.aicart.service;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.domain.Draft;
import com.sonchae.aicart.domain.DraftItem;
import com.sonchae.aicart.domain.MenuIngredient;
import com.sonchae.aicart.mapper.AiCartDraftMapper;
import com.sonchae.aicart.mapper.dto.DraftItemRow;
import com.sonchae.aicart.mapper.dto.DraftItemSlotRow;
import com.sonchae.aicart.mapper.dto.DraftMenuRow;
import com.sonchae.aicart.mapper.dto.DraftRow;
import com.sonchae.aicart.mapper.dto.DraftSlotRow;
import com.sonchae.aicart.mapper.dto.ProductNameRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 초안 읽기·쓰기 (트랜잭션 경계). LLM 을 부르는 계산은 {@link AiCartDraftService} 가 트랜잭션 밖에서 하고,
 * 여기서는 짧게 열어 통째로 저장한다. 저장은 읽을 때의 버전으로 확인한다 (낙관적 락).
 */
@Component
@RequiredArgsConstructor
public class AiCartDraftStore {

    private final AiCartDraftMapper mapper;

    /** 초안을 만들 메뉴 (재료 칸은 준비하면서 채운다) */
    public record MenuSeed(String menuKey, String menuName) {

        public static MenuSeed of(String menuKey, String menuName) {
            return new MenuSeed(menuKey, menuName);
        }
    }

    /** 준비 중 초안을 만든다: 이 대화의 알레르기와 메뉴만. 칸·담긴 상품은 아직 없다 (버전 0) */
    @Transactional
    public Long create(Long userId, Set<Long> allergenIds, List<MenuSeed> menus) {
        return create(userId, allergenIds, false, menus);
    }

    /** @param lowCalorie 열량 낮게 (회원의 건강 정보 값이나 첫 요청의 말) */
    @Transactional
    public Long create(Long userId, Set<Long> allergenIds, boolean lowCalorie, List<MenuSeed> menus) {
        DraftRow draft = DraftRow.forInsert(userId, lowCalorie);
        mapper.insertDraft(draft);
        if (!allergenIds.isEmpty()) {
            mapper.insertAllergens(draft.getId(), allergenIds);
        }
        for (MenuSeed seed : menus) {
            mapper.insertMenu(DraftMenuRow.forInsert(draft.getId(), seed.menuKey(), seed.menuName()));
        }
        return draft.getId();
    }

    /** 이 초안으로 결제한 주문 id. 없으면 null */
    public Long findPaidOrderId(Long draftId) {
        return mapper.findPaidOrderId(draftId);
    }

    /** 결제한 초안은 바꾸지도 다시 담지도 못한다 (주문과 내용이 어긋난다). 바꾸려면 복제한다 */
    public void requireUnpaid(Long draftId) {
        if (mapper.findPaidOrderId(draftId) != null) {
            throw new GeneralException(AiCartErrorCode._DRAFT_PAID);
        }
    }

    /** 초안을 만든 요청 문장 (내역 화면 제목. 요청이 300자까지라 칸에 다 들어간다) */
    @Transactional
    public void saveRequestMessage(Long draftId, String message) {
        mapper.updateRequestMessage(draftId, message.strip());
    }

    /** 메뉴마다 재료 칸을 복사해 넣는다 (① 결과). 취향 재료·기본 조미료는 안 담음(OFF), 나머지는 AUTO */
    @Transactional
    public void insertSlots(Map<Long, List<MenuIngredient>> ingredientsOfMenu) {
        ingredientsOfMenu.forEach((draftMenuId, ingredients) -> {
            for (MenuIngredient ingredient : ingredients) {
                SlotState state = ingredient.optional() || ingredient.basic() ? SlotState.OFF : SlotState.AUTO;
                mapper.insertSlot(DraftSlotRow.forInsert(draftMenuId, ingredient.id(), ingredient.ingredient(),
                        ingredient.seq(), ingredient.optional(), ingredient.basic(), state));
            }
        });
    }

    /** 사용자가 더 넣어 달라고 한 재료의 칸 하나 (담는 칸 AUTO, 취향 재료). 버전은 올리지 않는다 — 이어서 저장할 때 오른다 */
    @Transactional
    public void insertExtraSlot(Long draftMenuId, MenuIngredient ingredient, int seq) {
        mapper.insertSlot(DraftSlotRow.forInsert(draftMenuId, ingredient.id(), ingredient.ingredient(), seq, true, false, SlotState.AUTO));
    }

    /** 이 회원의 초안 (준비 중·작성 중·실패). 없거나 남의 것이면 404 */
    @Transactional(readOnly = true)
    public Draft load(Long userId, Long draftId) {
        return load(mapper.findOpen(draftId, userId).orElseThrow(() -> new GeneralException(AiCartErrorCode._DRAFT_NOT_FOUND)));
    }

    /** 백그라운드 준비용 (회원 확인 없이) */
    @Transactional(readOnly = true)
    public Draft loadForPreparing(Long draftId) {
        return load(mapper.findById(draftId).orElseThrow(() -> new GeneralException(AiCartErrorCode._DRAFT_NOT_FOUND)));
    }

    private Draft load(DraftRow draft) {
        Long draftId = draft.getId();
        Map<Long, List<Long>> slotsOfItem = mapper.findItemSlots(draftId).stream()
                .collect(Collectors.groupingBy(DraftItemSlotRow::getDraftItemId,
                        Collectors.mapping(DraftItemSlotRow::getDraftSlotId, Collectors.toList())));
        Map<Long, List<Draft.Slot>> slotsOfMenu = mapper.findSlots(draftId).stream()
                .collect(Collectors.groupingBy(DraftSlotRow::getDraftMenuId, Collectors.mapping(
                        s -> Draft.Slot.of(s.getId(), s.getMenuIngredientId(), s.getIngredient(), s.getSeq(), s.getOptional(),
                                s.getBasic(), s.getState()),
                        Collectors.toList())));
        Map<Long, List<DraftItem>> itemsOfMenu = mapper.findItems(draftId).stream()
                .collect(Collectors.groupingBy(DraftItemRow::getDraftMenuId, Collectors.mapping(
                        i -> DraftItem.of(i.getProductId(), i.getKind(), i.getPinned(), i.getQuantity(),
                                slotsOfItem.getOrDefault(i.getId(), List.of())),
                        Collectors.toList())));
        List<Draft.Menu> menus = mapper.findMenus(draftId).stream()
                .map(m -> Draft.Menu.of(m.getId(), m.getMenuKey(), m.getMenuName(), m.getReadyMealAllowed(),
                        slotsOfMenu.getOrDefault(m.getId(), List.of()), itemsOfMenu.getOrDefault(m.getId(), List.of())))
                .toList();
        Draft loaded = Draft.of(draft.getId(), draft.getUserId(), draft.getStatus(), draft.getVersion(),
                new HashSet<>(mapper.findAllergenIds(draftId)), new HashSet<>(mapper.findConfirmedProductIds(draftId)), menus);
        loaded.setLowCalorie(Boolean.TRUE.equals(draft.getLowCalorie()));
        return loaded;
    }

    /** 조건과 담긴 상품을 통째로 쓴다. 읽은 뒤 다른 요청이 먼저 저장했으면 409 이고 아무것도 쓰지 않는다 */
    @Transactional
    public void save(Draft draft) {
        if (mapper.increaseVersion(draft.id(), draft.version()) == 0) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
        mapper.updateLowCalorie(draft.id(), draft.lowCalorie());
        mapper.deleteAllergens(draft.id());
        if (!draft.allergenIds().isEmpty()) {
            mapper.insertAllergens(draft.id(), draft.allergenIds());
        }
        mapper.deleteConfirmedProducts(draft.id());
        if (!draft.confirmedProductIds().isEmpty()) {
            mapper.insertConfirmedProducts(draft.id(), draft.confirmedProductIds());
        }
        mapper.deleteItems(draft.id());
        List<DraftItemSlotRow> itemSlots = new ArrayList<>();
        for (Draft.Menu menu : draft.menus()) {
            mapper.updateReadyMealAllowed(menu.id(), menu.readyMealAllowed());
            menu.slots().forEach(s -> mapper.updateSlotState(s.id(), s.state()));
            for (DraftItem item : menu.items()) {
                DraftItemRow row = DraftItemRow.forInsert(menu.id(), item.productId(), item.quantity(), item.kind(), item.pinned());
                mapper.insertItem(row);
                item.slotIds().forEach(s -> itemSlots.add(DraftItemSlotRow.of(row.getId(), s)));
            }
        }
        if (!itemSlots.isEmpty()) {
            mapper.insertItemSlots(itemSlots);
        }
    }

    /**
     * 처음 계산 결과를 쓰고 작성 중으로 바꾼다 (한 트랜잭션). 그 사이 멈춘 준비로 정리돼 실패가 됐으면 409 이고 아무것도 쓰지 않는다
     * (버전 올리기가 준비 중·작성 중에서만 된다).
     */
    @Transactional
    public void saveAndMarkReady(Draft draft) {
        save(draft);
        mapper.updateStatus(draft.id(), DraftStatus.PREPARING, DraftStatus.DRAFTING);
    }

    /** 준비 실패. 준비 중일 때만 바꾸고, 바꿨으면 true (이미 작성 중이거나 정리돼 실패면 false) */
    @Transactional
    public boolean markFailed(Long draftId) {
        return mapper.updateStatus(draftId, DraftStatus.PREPARING, DraftStatus.FAILED) == 1;
    }

    /** 장바구니로 넘긴 초안으로 바꾼다. 작성 중이고 본 버전 그대로일 때만 바꾸고, 아니면 409 (두 번 넘기지 않게) */
    @Transactional
    public void markCommitted(Long draftId, long version) {
        if (mapper.markCommitted(draftId, version) == 0) {
            throw new GeneralException(AiCartErrorCode._DRAFT_VERSION_CONFLICT);
        }
    }

    /** 실패 알림에 쓸 초안 주인과 메뉴 이름 */
    public record FailedDraft(Long draftId, Long userId, String menuNames) {

        public static FailedDraft of(Long draftId, Long userId, String menuNames) {
            return new FailedDraft(draftId, userId, menuNames);
        }
    }

    /**
     * staleAfter 보다 오래 준비 중인 초안을 실패로 바꾼다 (서버가 계산 중에 꺼져 아무도 끝내지 않는 초안).
     * 준비 중일 때만 바꾸니, 그 사이 끝난 초안은 그대로 두고 돌려주지도 않는다.
     */
    @Transactional
    public List<FailedDraft> failStalePreparing(Duration staleAfter, int limit) {
        List<FailedDraft> failed = new ArrayList<>();
        for (Long draftId : mapper.findStalePreparing(staleAfter.toSeconds(), limit)) {
            if (mapper.updateStatus(draftId, DraftStatus.PREPARING, DraftStatus.FAILED) == 1) {
                DraftRow draft = mapper.findById(draftId).orElseThrow();
                String menus = mapper.findMenus(draftId).stream().map(DraftMenuRow::getMenuName).collect(Collectors.joining("·"));
                failed.add(FailedDraft.of(draftId, draft.getUserId(), menus));
            }
        }
        return failed;
    }

    @Transactional(readOnly = true)
    public Map<Long, String> findProductNames(Collection<Long> productIds) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        return mapper.findProductNames(productIds).stream().collect(Collectors.toMap(ProductNameRow::getId, ProductNameRow::getName));
    }
}
