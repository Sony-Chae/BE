package com.sonchae.aicart.controller.dto.request;

import com.sonchae.aicart.domain.DraftChange;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record DraftUpdateRequest(
        @Schema(description = "마지막으로 본 초안 버전. 그 사이에 바뀌었으면 409", example = "1")
        @NotNull(message = "버전(version)을 입력해주세요.") Long version,
        @Schema(description = "순서대로 적용할 변경. 빈 목록이면 다시 계산만 한다")
        @NotNull(message = "변경 목록(changes)을 입력해주세요.")
        @Size(max = 50, message = "변경은 한 번에 50개까지입니다.")
        List<@Valid DraftChangeRequest> changes
) {
    public List<DraftChange> toDraftChanges() {
        return changes.stream().map(DraftChangeRequest::toDraftChange).toList();
    }
}
