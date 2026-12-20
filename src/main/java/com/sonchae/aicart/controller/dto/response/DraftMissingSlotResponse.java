package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.CandidateStatus;
import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "담지 못한 칸과 그 이유 (uncoveredSlotIds 의 칸마다)")
public record DraftMissingSlotResponse(
        @Schema(example = "14") Long slotId,
        @Schema(description = "NOT_IN_CATALOG·NO_FIT (우리 상품에 없음 → 못 찾은 재료) | OUT_OF_STOCK (모두 품절) | "
                + "ALL_EXCLUDED_BY_ALLERGY (알레르기가 든 상품뿐) | NEEDS_CONFIRMATION (알레르기 표시가 없는 상품뿐) → 뺀 재료. "
                + "AVAILABLE 이면 이유를 모른다 (못 찾은 재료로)", example = "NEEDS_CONFIRMATION")
        CandidateStatus status,
        @Schema(description = "알레르기 표시가 없어 뺀 상품 수", example = "12") int unconfirmedCount
) {
    public static DraftMissingSlotResponse of(Long slotId, CandidateStatus status, int unconfirmedCount) {
        return new DraftMissingSlotResponse(slotId, status, unconfirmedCount);
    }
}
