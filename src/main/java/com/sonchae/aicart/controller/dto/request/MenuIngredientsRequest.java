package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "메뉴 재료 조회 조건")
public record MenuIngredientsRequest(
        @Schema(description = "메뉴 이름. 공백은 무시하고 같은 메뉴로 본다", example = "부대찌개")
        @NotBlank(message = "menu 를 입력해주세요.")
        @Size(max = 50, message = "menu 는 50자 이하로 입력해주세요.")
        String menu
) {
}
