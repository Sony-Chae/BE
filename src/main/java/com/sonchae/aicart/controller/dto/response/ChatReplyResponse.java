package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.controller.dto.request.DraftChangeRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "대화 한 마디의 결과. 답 문장은 화면이 actions·draft 로 만든다 (LLM 은 동작만 고른다)")
public record ChatReplyResponse(
        @Schema(description = "고른 동작과 처리 결과 (순서대로). 비었으면 할 수 있는 일을 안내한다") List<ChatActionResultResponse> actions,
        @Schema(description = "바로 적용했으면 바뀐 초안 (PATCH 응답과 같은 모양), 아니면 null") DraftResponse draft,
        @Schema(description = "물어봐야 할 때 확인 후 적용할 변경. 사용자가 확인하면 이 목록을 그대로 PATCH 한다. 아니면 빈 목록")
        List<DraftChangeRequest> pendingChanges,
        @Schema(description = "완제품으로 바꿀 때 빠질 직접 고른 상품 수", example = "0") int pinnedCount,
        @Schema(description = "PAY 를 골랐으면 지갑 잔액·필요한 금액, 아니면 null", nullable = true) ChatPaymentResponse payment
) {
    public static ChatReplyResponse of(List<ChatActionResultResponse> actions, DraftResponse draft, List<DraftChangeRequest> pendingChanges,
                                       int pinnedCount, ChatPaymentResponse payment) {
        return new ChatReplyResponse(List.copyOf(actions), draft, List.copyOf(pendingChanges), pinnedCount, payment);
    }
}
