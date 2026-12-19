package com.sonchae.aicart.controller.dto.request;

import com.sonchae.aicart.constants.CartMergePolicy;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DraftCommitRequest(
        @Schema(description = "마지막으로 본 초안 버전. 그 사이에 바뀌었으면 409", example = "3")
        @NotNull(message = "버전(version)을 입력해주세요.") Long version,
        @Schema(description = "초안 상품이 장바구니에 이미 있을 때: ADD(수량 더하기) | REPLACE(초안 수량으로 바꾸기). "
                + "비우면 겹치는 상품이 있을 때 409 (details 에 겹치는 상품) 로 묻는다", example = "ADD", nullable = true)
        CartMergePolicy onExisting
) {
}
