package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "메뉴 재료 하나의 후보 조회 조건")
public record MenuIngredientCandidateRequest(
        @Schema(description = "이번 요청에만 쓸 알레르기 이름 (\"이 대화에서만\"). 보내지 않으면 내 알레르기(저장값)로 거른다. "
                + "빈 값(allergies=)을 보내면 알레르기 없이", example = "[\"우유\"]")
        @Size(max = 30, message = "allergies 는 30개 이하로 보내주세요.")
        List<@Size(max = 30, message = "알레르기 이름은 30자 이하로 입력해주세요.") String> allergies,

        @Schema(description = "후보에서 뺄 상품 id", example = "[]")
        @Size(max = 100, message = "excludeProductIds 는 100개 이하로 보내주세요.")
        List<Long> excludeProductIds,

        @Schema(description = "직전 응답의 candidates.nextCursor. 첫 페이지는 비워 둔다. 조건을 바꾸면 비우고 처음부터 다시 요청한다.")
        @Size(max = 200, message = "cursor 형식이 올바르지 않습니다.")
        String cursor,

        @Schema(description = "한 번에 가져올 후보 수 (1~50)", example = "5", defaultValue = "5")
        @Min(value = 1, message = "size 는 1 이상이어야 합니다.")
        @Max(value = 50, message = "size 는 50 이하여야 합니다.")
        Integer size,

        @Schema(description = "true 면 알레르기 표시가 없어 '확인 필요' 로 뺀 상품만 돌려준다 (장바구니의 [재료 직접 고르기]). "
                + "화면은 경고와 함께 보여 주고, 고르면 PIN 에 confirmUnlabeled=true 를 보낸다. LLM 판정은 새로 하지 않는다",
                example = "false", defaultValue = "false")
        Boolean unlabeledOnly
) {
    public MenuIngredientCandidateRequest {
        if (excludeProductIds == null) excludeProductIds = List.of();
        if (cursor != null && cursor.isBlank()) cursor = null;
        if (size == null) size = 5;
        if (unlabeledOnly == null) unlabeledOnly = false;
    }

    /** allergies 를 보내지 않았으면 회원이 저장한 알레르기를 쓴다 */
    public boolean usesSavedAllergies() {
        return allergies == null;
    }
}
