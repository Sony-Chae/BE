package com.sonchae.aicart.mapper;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.mapper.dto.DraftHistoryAmountRow;
import com.sonchae.aicart.mapper.dto.DraftHistoryMenuRow;
import com.sonchae.aicart.mapper.dto.DraftHistoryRow;
import com.sonchae.aicart.mapper.dto.DraftItemRow;
import com.sonchae.aicart.mapper.dto.DraftItemSlotRow;
import com.sonchae.aicart.mapper.dto.DraftMenuRow;
import com.sonchae.aicart.mapper.dto.DraftPaidOrderRow;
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

    /** 초안을 만든 요청 문장 (내역 화면 제목) */
    int updateRequestMessage(@Param("draftId") Long draftId, @Param("requestMessage") String requestMessage);

    /** 내역: 내 초안 최신순 (준비 중·작성 중·담음). cursorId 보다 작은 id 만 */
    List<DraftHistoryRow> findHistory(@Param("userId") Long userId, @Param("cursorId") Long cursorId, @Param("limit") int limit);

    List<DraftHistoryMenuRow> findHistoryMenus(@Param("draftIds") Collection<Long> draftIds);

    List<DraftHistoryAmountRow> findHistoryAmounts(@Param("draftIds") Collection<Long> draftIds);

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

    /** 내 작성 중·담은 초안을 버림으로. 바뀐 행이 0 이면 없거나 남의 초안, 준비 중·이미 지운 초안 */
    int markAbandoned(@Param("draftId") Long draftId, @Param("userId") Long userId);

    int updateLowCalorie(@Param("draftId") Long draftId, @Param("lowCalorie") boolean lowCalorie);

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

    /** 알레르기 표시가 없지만 사용자가 직접 확인한 상품 */
    List<Long> findConfirmedProductIds(@Param("draftId") Long draftId);

    int deleteConfirmedProducts(@Param("draftId") Long draftId);

    int insertConfirmedProducts(@Param("draftId") Long draftId, @Param("productIds") Collection<Long> productIds);

    int updateReadyMealAllowed(@Param("draftMenuId") Long draftMenuId, @Param("allowed") boolean allowed);

    int updateSlotState(@Param("slotId") Long slotId, @Param("state") SlotState state);

    /** 담긴 상품 전부 (덮는 칸은 FK CASCADE) */
    int deleteItems(@Param("draftId") Long draftId);

    int insertItem(DraftItemRow row);

    int insertItemSlots(@Param("rows") List<DraftItemSlotRow> rows);

    List<ProductNameRow> findProductNames(@Param("ids") Collection<Long> ids);

    /** 이 초안으로 결제한 주문 (PAID). 없으면 null. 취소한 주문은 세지 않는다 */
    Long findPaidOrderId(@Param("draftId") Long draftId);

    List<DraftPaidOrderRow> findPaidOrderIds(@Param("draftIds") Collection<Long> draftIds);

    /** 복제본에 원본의 요청 문장을 옮긴다 (내역 화면 제목) */
    int copyRequestMessage(@Param("fromDraftId") Long fromDraftId, @Param("toDraftId") Long toDraftId);

    /** 회원 탈퇴 시 전부 삭제. 메뉴·칸·상품·알레르기는 FK CASCADE 로 같이 지워지고, 주문은 연결만 끊긴다 */
    int deleteByUserId(@Param("userId") Long userId);
}
