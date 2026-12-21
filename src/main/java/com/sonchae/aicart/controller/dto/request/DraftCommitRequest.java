package com.sonchae.aicart.controller.dto.request;

import com.sonchae.aicart.constants.DraftCommitMode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record DraftCommitRequest(
        @Schema(description = "마지막으로 본 초안 버전. 그 사이에 바뀌었으면 409", example = "3")
        @NotNull(message = "버전(version)을 입력해주세요.") Long version,
        @Schema(description = "장바구니에 같은 요리로 담아 둔 상품이 있을 때: ADD(그대로 두고 더 담기, 기본) | REPLACE(그 상품을 빼고 이 초안으로 바꾸기)",
                example = "ADD") DraftCommitMode mode
) {
    public DraftCommitRequest(Long version) {
        this(version, DraftCommitMode.ADD);
    }

    /** mode 를 안 보내면 ADD */
    public DraftCommitMode modeOrDefault() {
        return mode == null ? DraftCommitMode.ADD : mode;
    }
}
