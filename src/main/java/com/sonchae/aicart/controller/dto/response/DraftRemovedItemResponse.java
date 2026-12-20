package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.DraftRemovalReason;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "이번 변경에서 빠진 상품")
public record DraftRemovedItemResponse(
        @Schema(description = "초안 메뉴 id", example = "3") Long draftMenuId,
        @Schema(description = "상품 id", example = "5120") Long productId,
        @Schema(description = "상품 이름", example = "원조볶음김치") String name,
        @Schema(description = "REQUESTED(사용자가 뺌) | SWAPPED(다른 상품으로 바꿈) | ALLERGY | OUT_OF_STOCK | DIY(직접 할 재료를 품음) | "
                + "REBUILT(완제품 켜기·끄기로 다시 꾸림)", example = "SWAPPED") DraftRemovalReason reason
) {
    public static DraftRemovedItemResponse of(Long draftMenuId, Long productId, String name, DraftRemovalReason reason) {
        return new DraftRemovedItemResponse(draftMenuId, productId, name, reason);
    }
}
