package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.DraftNoticeType;
import com.sonchae.aicart.domain.DraftNotice;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "초안 안내 문구 (서버가 초안 상태로 만든 정해진 문장)")
public record DraftNoticeResponse(
        @Schema(description = "MISSING_INGREDIENT(못 찾은 재료) | READY_MEAL(완제품으로 담음) | PARTIAL(여러 재료를 하나로 담음) | "
                + "READY_MEAL_ABSENT(완제품을 알레르기·표시 없음·품절로 못 담았거나 직접 요리로 바꿔 재료로 담음) | SIMILAR_DISH(비슷한 요리로 담음) | CONTAINED(들어 있어 빼도 됨) | REMOVED_PINNED(고정 상품을 뺌) | PREFERENCE_OFF(취향 재료 안 담음: slotIds 로 넣기 버튼) | BASIC_SEASONING(기본 조미료 안 담음) | AT_HOME(집에 있어 안 담음) | EXCLUDED(필요한 재료를 빼기로 해 안 담음)",
                example = "PARTIAL") DraftNoticeType type,
        @Schema(description = "어느 메뉴의 안내인지. 메뉴와 상관없으면 null", example = "3") Long draftMenuId,
        @Schema(description = "관련 칸 (화면이 강조할 곳)", example = "[11, 12, 13]") List<Long> slotIds,
        @Schema(description = "관련 상품. 없으면 null", example = "5120") Long productId,
        @Schema(description = "보여 줄 문장", example = "된장·고춧가루·다진 마늘은 된장찌개양념 하나로 담았어요.") String text
) {
    public static DraftNoticeResponse from(DraftNotice notice) {
        return new DraftNoticeResponse(notice.type(), notice.draftMenuId(), notice.slotIds(), notice.productId(), notice.text());
    }
}
