package com.sonchae.aicart.mapper;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.mapper.dto.DraftItemRow;
import com.sonchae.aicart.mapper.dto.DraftItemSlotRow;
import com.sonchae.aicart.mapper.dto.DraftMenuRow;
import com.sonchae.aicart.mapper.dto.DraftRow;
import com.sonchae.aicart.mapper.dto.DraftSlotRow;
import com.sonchae.aicart.mapper.dto.ProductNameRow;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** AI 장바구니 초안 (ai_cart_draft*) */
@Mapper
public interface AiCartDraftMapper {

    int insertDraft(DraftRow row);

    int insertMenu(DraftMenuRow row);

    int insertSlot(DraftSlotRow row);

    int insertAllergens(@Param("draftId") Long draftId, @Param("allergenIds") Collection<Long> allergenIds);

    /** 이 회원의 초안 (준비 중·작성 중·실패. 담았거나 버린 것은 없다) */
    Optional<DraftRow> findOpen(@Param("draftId") Long draftId, @Param("userId") Long userId);

    /** 백그라운드 준비용: 회원 확인 없이 */
    Optional<DraftRow> findById(@Param("draftId") Long draftId);

    /** @return 0 이면 from 상태가 아니었다 */
    /** staleSeconds 초보다 오래 준비 중인 초안 (멈춘 준비 정리용). 기준은 DB 시계 */
    List<Long> findStalePreparing(@Param("staleSeconds") long staleSeconds, @Param("limit") int limit);

    int markCommitted(@Param("draftId") Long draftId, @Param("version") long version);

    int updateStatus(@Param("draftId") Long draftId, @Param("from") DraftStatus from, @Param("to") DraftStatus to);

    List<Long> findAllergenIds(@Param("draftId") Long draftId);

    List<DraftMenuRow> findMenus(@Param("draftId") Long draftId);

    List<DraftSlotRow> findSlots(@Param("draftId") Long draftId);

    List<DraftItemRow> findItems(@Param("draftId") Long draftId);

    List<DraftItemSlotRow> findItemSlots(@Param("draftId") Long draftId);

    /** 읽을 때의 버전이 그대로일 때만 올린다 (준비 중·작성 중만). 0 이면 그 사이에 다른 요청이 바꿨다 */
    int increaseVersion(@Param("draftId") Long draftId, @Param("version") long version);

    int deleteAllergens(@Param("draftId") Long draftId);

    int updateReadyMealAllowed(@Param("draftMenuId") Long draftMenuId, @Param("allowed") boolean allowed);

    int updateSlotState(@Param("slotId") Long slotId, @Param("state") SlotState state);

    /** 담긴 상품 전부 (덮는 칸은 FK CASCADE) */
    int deleteItems(@Param("draftId") Long draftId);

    int insertItem(DraftItemRow row);

    int insertItemSlots(@Param("rows") List<DraftItemSlotRow> rows);

    List<ProductNameRow> findProductNames(@Param("ids") Collection<Long> ids);
}
