package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.DraftStatus;
import com.sonchae.aicart.mapper.dto.DraftHistoryAmountRow;
import com.sonchae.aicart.mapper.dto.DraftHistoryRow;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import java.util.List;

@Schema(description = "AI 장보기 내역 한 건 (초안)")
public record DraftHistoryResponse(
        @Schema(example = "6") Long draftId,
        @Schema(description = "PREPARING (준비 중) | DRAFTING (작성 중: 이어서 고칠 수 있다) | COMMITTED (장바구니에 담음)", example = "DRAFTING")
        DraftStatus status,
        @Schema(description = "초안을 만든 요청 문장. 2026-12-21 전에 만든 초안은 null (화면은 메뉴 이름으로 대신)",
                example = "부대찌개 해줘, 김치는 집에 있어", nullable = true)
        String message,
        @Schema(description = "메뉴 이름 (만든 순서)", example = "[\"부대찌개\"]") List<String> menuNames,
        @Schema(description = "담긴 상품 수", example = "4") int itemCount,
        @Schema(description = "담긴 상품의 지금 판매가 × 수량 합 (표시용. 배송비 제외)", example = "32890") long amount,
        @Schema(description = "만든 시각 (KST)", example = "2026-12-21T01:40:00") LocalDateTime createdAt,
        @Schema(description = "이 초안으로 결제한 주문 id. 없으면 null (결제 전)", example = "1664", nullable = true) Long paidOrderId
) {
    public static DraftHistoryResponse of(DraftHistoryRow row, List<String> menuNames, DraftHistoryAmountRow amount, Long paidOrderId) {
        return new DraftHistoryResponse(row.draftId(), row.status(), row.requestMessage(), List.copyOf(menuNames),
                amount == null ? 0 : amount.itemCount(), amount == null ? 0 : amount.amount(), row.createdAt(), paidOrderId);
    }
}
