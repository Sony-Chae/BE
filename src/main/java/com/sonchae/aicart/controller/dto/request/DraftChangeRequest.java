package com.sonchae.aicart.controller.dto.request;

import com.sonchae.aicart.constants.DraftChangeType;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.domain.DraftChange;
import com.sonchae.global.payload.code.error.AiCartErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import java.util.Set;

@Schema(description = "초안 변경 하나. type 에 따라 필요한 칸만 채운다")
public record DraftChangeRequest(
        @Schema(description = "SET_SLOT_STATE(slotId, state) | SET_READY_MEAL_ALLOWED(draftMenuId, allowed) | PIN(slotId, productId) | "
                + "UNPIN(slotId) | SET_ALLERGIES(allergenIds)", example = "SET_SLOT_STATE")
        @NotNull(message = "변경 종류(type)를 입력해주세요.") DraftChangeType type,
        @Schema(description = "칸 id", example = "11") Long slotId,
        @Schema(description = "초안 메뉴 id", example = "3") Long draftMenuId,
        @Schema(description = "칸 상태: AUTO | DIY | HOME | OFF (고정은 PIN 으로)", example = "HOME") SlotState state,
        @Schema(description = "완제품 쓰기", example = "false") Boolean allowed,
        @Schema(description = "고정할 상품 id", example = "5120") Long productId,
        @Schema(description = "이 대화의 알레르기 id 전부 (빈 목록이면 알레르기 없음)", example = "[5]") Set<Long> allergenIds
) {
    /** 종류에 필요한 칸이 비었으면 400 (AICART400-INVALID_DRAFT_CHANGE) */
    public DraftChange toDraftChange() {
        return switch (type) {
            case SET_SLOT_STATE -> DraftChange.setSlotState(require(slotId), require(state));
            case SET_READY_MEAL_ALLOWED -> DraftChange.setReadyMealAllowed(require(draftMenuId), require(allowed));
            case PIN -> DraftChange.pin(require(slotId), require(productId));
            case UNPIN -> DraftChange.unpin(require(slotId));
            case SET_ALLERGIES -> DraftChange.setAllergies(require(allergenIds));
        };
    }

    private static <T> T require(T value) {
        if (value == null) {
            throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        }
        return value;
    }
}
