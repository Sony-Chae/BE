package com.sonchae.aicart.controller.dto.response;

import com.sonchae.aicart.constants.ChatActionStatus;
import com.sonchae.aicart.constants.ChatActionType;
import com.sonchae.aicart.domain.ChatActionResult;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "대화 동작 하나의 처리 결과. 화면은 이것으로 답 문장을 만든다")
public record ChatActionResultResponse(
        @Schema(description = "EXCLUDE(빼기) | HAVE(집에 있음) | INCLUDE(다시 넣기) | READY_MEAL(완제품으로) | COOK_MYSELF(직접 요리로) | "
                + "RESET(처음 추천으로) | ALLERGY(알레르기 추가) | ALTERNATIVES(다른 상품 보기) | BY_INGREDIENT(재료별로 보기) | PAY(결제, payment 를 본다) | NEW_MENU(다른 요리) | UNSUPPORTED(할 수 없는 요청)",
                example = "EXCLUDE") ChatActionType type,
        @Schema(description = "APPLIED(적용함) | PROPOSED(확인 후 적용) | UNCHANGED(이미 그렇게 돼 있음) | NOT_FOUND(대상을 못 찾음) | NO_PRODUCT(넣어 달라고 한 재료 칸은 더했지만 담을 상품이 없음) | "
                + "INFO(장바구니를 바꾸지 않는 동작)", example = "APPLIED") ChatActionStatus status,
        @Schema(description = "찾은 대상: 재료 이름 (칸 이름 그대로) · 알레르기 이름 (23종) · 요리 이름", example = "[\"양파\", \"대파\"]")
        List<String> targets,
        @Schema(description = "찾지 못한 대상 (사용자가 말한 그대로). ALLERGY 면 23종에 없어 거를 수 없는 이름", example = "[]")
        List<String> missing,
        @Schema(description = "ALTERNATIVES·BY_INGREDIENT 면 화면이 열 칸 id, 아니면 null", example = "11") Long slotId
) {
    public static ChatActionResultResponse from(ChatActionResult result) {
        return new ChatActionResultResponse(result.type(), result.status(), result.targets(), result.missing(), result.slotId());
    }
}
