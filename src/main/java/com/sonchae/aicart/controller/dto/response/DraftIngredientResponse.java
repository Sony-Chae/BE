package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.IngredientType;
import com.sonchae.aicart.constants.SlotState;
import com.sonchae.aicart.domain.DraftView;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "메뉴에 필요한 재료 한 칸 (재료 목록이 담긴 상품의 근거)")
public record DraftIngredientResponse(
        @Schema(description = "초안 칸 id (변경 요청에 쓴다)", example = "11") Long slotId,
        @Schema(description = "메뉴 재료 id (재료 후보 API 에 쓴다). 재료 목록이 다시 만들어졌으면 null", example = "17") Long menuIngredientId,
        @Schema(description = "재료 이름", example = "된장") String ingredient,
        @Schema(description = "REQUIRED(필수) | PREFERENCE(취향, 처음엔 안 담음) | BASIC_SEASONING(기본 조미료, 처음엔 안 담음)",
                example = "REQUIRED") IngredientType type,
        @Schema(description = "이 요리에 맞는 상품 형태 (재료를 뽑을 때 정한 기준). 없으면 null", example = "찌개용 된장, 쌈장 제외")
        String criteria,
        @Schema(description = "AUTO(서버가 채움) | DIY(직접: 재료 하나짜리 상품만) | PINNED(고른 상품으로 고정) | HOME(집에 있음) | OFF(안 담음) "
                + "| EXCLUDED(빼 달라고 함: 이 재료가 든 완제품·묶음도 안 쓴다)",
                example = "AUTO") SlotState state
) {
    public static DraftIngredientResponse of(DraftView.SlotView slot, String criteria) {
        return new DraftIngredientResponse(slot.slotId(), slot.menuIngredientId(), slot.ingredient(),
                IngredientType.of(slot.optional(), slot.basic()), criteria, slot.state());
    }
}
