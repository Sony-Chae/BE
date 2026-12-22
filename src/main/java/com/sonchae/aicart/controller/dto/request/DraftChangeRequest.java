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
                + "UNPIN(slotId) | REMOVE_ITEM(productId) | ADD_READY_MEAL(draftMenuId, productId) | RESET_MENU(draftMenuId) | SET_ALLERGIES(allergenIds) | "
                + "SET_LOW_CALORIE(lowCalorie) | ADD_INGREDIENT(draftMenuId, ingredient)", example = "SET_SLOT_STATE")
        @NotNull(message = "변경 종류(type)를 입력해주세요.") DraftChangeType type,
        @Schema(description = "칸 id", example = "11") Long slotId,
        @Schema(description = "초안 메뉴 id", example = "3") Long draftMenuId,
        @Schema(description = "칸 상태: AUTO | DIY | HOME | OFF (따로 안 삼) | EXCLUDED (빼 달라고 함: 이 재료가 든 완제품·묶음도 안 씀) (고정은 PIN 으로)", example = "HOME") SlotState state,
        @Schema(description = "완제품 쓰기", example = "false") Boolean allowed,
        @Schema(description = "고정할·뺄 상품 id", example = "5120") Long productId,
        @Schema(description = "이 대화의 알레르기 id 전부 (빈 목록이면 알레르기 없음)", example = "[5]") Set<Long> allergenIds,
        @Schema(description = "PIN 에서만: 알레르기 표시가 없는 상품을 사용자가 직접 확인하고 골랐다 ([재료 직접 고르기]). "
                + "그 상품은 이 대화에서 '확인 필요' 로 빼지 않는다 (알레르기를 바꾸면 다시 확인)", example = "false")
        Boolean confirmUnlabeled,
        @Schema(description = "SET_LOW_CALORIE 에서만: 열량 낮게 (다이어트 중). 같은 재료의 상품 중 100g당 열량 표시가 낮은 쪽을 고른다", example = "true")
        Boolean lowCalorie,
        @Schema(description = "ADD_INGREDIENT 에서만: 더 넣을 재료 이름 (30자 이내). 요리의 재료 목록에 없는 재료", example = "화이트 초콜릿")
        String ingredient
) {
    private static final int MAX_INGREDIENT_LENGTH = 30;

    /** 서버가 만든 변경을 화면에 돌려줄 때 (대화의 확인 후 적용할 변경). 화면은 그대로 PATCH 한다 */
    public static DraftChangeRequest from(DraftChange change) {
        return switch (change) {
            case DraftChange.SetSlotState c -> new DraftChangeRequest(DraftChangeType.SET_SLOT_STATE, c.slotId(), null, c.state(), null, null, null, null, null, null);
            case DraftChange.SetReadyMealAllowed c ->
                    new DraftChangeRequest(DraftChangeType.SET_READY_MEAL_ALLOWED, null, c.draftMenuId(), null, c.allowed(), null, null, null, null, null);
            case DraftChange.Pin c ->
                    new DraftChangeRequest(DraftChangeType.PIN, c.slotId(), null, null, null, c.productId(), null, c.confirmUnlabeled() ? true : null, null, null);
            case DraftChange.Unpin c -> new DraftChangeRequest(DraftChangeType.UNPIN, c.slotId(), null, null, null, null, null, null, null, null);
            case DraftChange.RemoveItem c -> new DraftChangeRequest(DraftChangeType.REMOVE_ITEM, null, null, null, null, c.productId(), null, null, null, null);
            case DraftChange.AddReadyMeal c ->
                    new DraftChangeRequest(DraftChangeType.ADD_READY_MEAL, null, c.draftMenuId(), null, null, c.productId(), null, null, null, null);
            case DraftChange.ResetMenu c -> new DraftChangeRequest(DraftChangeType.RESET_MENU, null, c.draftMenuId(), null, null, null, null, null, null, null);
            case DraftChange.SetAllergies c ->
                    new DraftChangeRequest(DraftChangeType.SET_ALLERGIES, null, null, null, null, null, java.util.Set.copyOf(c.allergenIds()), null, null, null);
            case DraftChange.SetLowCalorie c ->
                    new DraftChangeRequest(DraftChangeType.SET_LOW_CALORIE, null, null, null, null, null, null, null, c.lowCalorie(), null);
            case DraftChange.AddIngredient c ->
                    new DraftChangeRequest(DraftChangeType.ADD_INGREDIENT, null, c.draftMenuId(), null, null, null, null, null, null, c.ingredient());
        };
    }

    /** 종류에 필요한 칸이 비었으면 400 (AICART400-INVALID_DRAFT_CHANGE) */
    public DraftChange toDraftChange() {
        return switch (type) {
            case SET_SLOT_STATE -> DraftChange.setSlotState(require(slotId), require(state));
            case SET_READY_MEAL_ALLOWED -> DraftChange.setReadyMealAllowed(require(draftMenuId), require(allowed));
            case PIN -> Boolean.TRUE.equals(confirmUnlabeled) ? DraftChange.pinConfirmed(require(slotId), require(productId))
                    : DraftChange.pin(require(slotId), require(productId));
            case UNPIN -> DraftChange.unpin(require(slotId));
            case REMOVE_ITEM -> DraftChange.removeItem(require(productId));
            case ADD_READY_MEAL -> DraftChange.addReadyMeal(require(draftMenuId), require(productId));
            case RESET_MENU -> DraftChange.resetMenu(require(draftMenuId));
            case SET_ALLERGIES -> DraftChange.setAllergies(require(allergenIds));
            case SET_LOW_CALORIE -> DraftChange.setLowCalorie(require(lowCalorie));
            case ADD_INGREDIENT -> {
                String name = require(ingredient).strip();
                if (name.isEmpty() || name.length() > MAX_INGREDIENT_LENGTH) {
                    throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
                }
                yield DraftChange.addIngredient(require(draftMenuId), name);
            }
        };
    }

    private static <T> T require(T value) {
        if (value == null) {
            throw new GeneralException(AiCartErrorCode._INVALID_DRAFT_CHANGE);
        }
        return value;
    }
}
