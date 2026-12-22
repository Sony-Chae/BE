package com.sonchae.aicart.service;

import com.sonchae.aicart.controller.dto.response.DraftResponse;
import com.sonchae.aicart.mapper.AiCartDraftMapper;
import com.sonchae.aicart.mapper.dto.DraftItemRow;
import com.sonchae.aicart.mapper.dto.DraftItemSlotRow;
import com.sonchae.aicart.mapper.dto.DraftMenuRow;
import com.sonchae.aicart.mapper.dto.DraftRow;
import com.sonchae.aicart.mapper.dto.DraftSlotRow;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 초안 복제. 결제한 초안은 바꿀 수 없어 (주문과 내용이 어긋난다), 같은 내용으로 새 초안을 만들어 거기서 고친다.
 * <p>행을 그대로 옮긴다 — 메뉴·칸(상태 포함)·담긴 상품·덮는 칸·이 대화의 알레르기·직접 확인한 상품·열량 낮게·요청 문장.
 * LLM 을 부르지 않고 다시 계산하지도 않는다: 복제본은 원본과 같은 장바구니로 시작하고, 품절·알레르기는 다음 변경 때
 * 평소대로 걸러진다. 결제 여부는 옮기지 않는다 (새 초안은 결제 전).
 */
@Service
@RequiredArgsConstructor
public class AiCartDraftCopyService {

    private final AiCartDraftMapper mapper;
    private final AiCartDraftService draftService;

    @Transactional
    public DraftResponse copy(Long userId, Long draftId) {
        DraftRow source = mapper.findOpen(draftId, userId)
                .orElseThrow(() -> new GeneralException(AiCartErrorCode._DRAFT_NOT_FOUND));
        if (!source.getStatus().editable()) { // 준비 중·준비 실패 초안은 옮길 내용이 없다
            throw new GeneralException(AiCartErrorCode._DRAFT_NOT_READY);
        }
        DraftRow copy = DraftRow.forCopy(userId, Boolean.TRUE.equals(source.getLowCalorie()));
        mapper.insertDraft(copy);
        Long copyId = copy.getId();
        mapper.copyRequestMessage(draftId, copyId);

        List<Long> allergenIds = mapper.findAllergenIds(draftId);
        if (!allergenIds.isEmpty()) {
            mapper.insertAllergens(copyId, allergenIds);
        }
        List<Long> confirmedProductIds = mapper.findConfirmedProductIds(draftId);
        if (!confirmedProductIds.isEmpty()) {
            mapper.insertConfirmedProducts(copyId, confirmedProductIds);
        }

        // 원본 id → 복제본 id. 칸·상품이 메뉴를, 덮는 칸이 상품과 칸을 가리킨다
        Map<Long, Long> menuIds = new HashMap<>();
        for (DraftMenuRow menu : mapper.findMenus(draftId)) {
            DraftMenuRow row = DraftMenuRow.forCopy(copyId, menu.getMenuKey(), menu.getMenuName(),
                    !Boolean.FALSE.equals(menu.getReadyMealAllowed()));
            mapper.insertMenu(row);
            menuIds.put(menu.getId(), row.getId());
        }
        Map<Long, Long> slotIds = new HashMap<>();
        for (DraftSlotRow slot : mapper.findSlots(draftId)) {
            DraftSlotRow row = DraftSlotRow.forInsert(menuIds.get(slot.getDraftMenuId()), slot.getMenuIngredientId(), slot.getIngredient(),
                    slot.getSeq(), slot.getOptional(), slot.getBasic(), slot.getState());
            mapper.insertSlot(row);
            slotIds.put(slot.getId(), row.getId());
        }
        Map<Long, Long> itemIds = new HashMap<>();
        for (DraftItemRow item : mapper.findItems(draftId)) {
            DraftItemRow row = DraftItemRow.forInsert(menuIds.get(item.getDraftMenuId()), item.getProductId(), item.getQuantity(),
                    item.getKind(), item.getPinned());
            mapper.insertItem(row);
            itemIds.put(item.getId(), row.getId());
        }
        List<DraftItemSlotRow> itemSlots = mapper.findItemSlots(draftId).stream()
                .map(x -> DraftItemSlotRow.of(itemIds.get(x.getDraftItemId()), slotIds.get(x.getDraftSlotId())))
                .toList();
        if (!itemSlots.isEmpty()) {
            mapper.insertItemSlots(itemSlots);
        }
        return draftService.getDraft(userId, copyId);
    }
}
