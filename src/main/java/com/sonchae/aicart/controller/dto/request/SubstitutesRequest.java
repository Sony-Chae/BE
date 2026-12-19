package com.sonchae.aicart.controller.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

@Schema(description = "대신할 상품 조회 조건")
public record SubstitutesRequest(
        @Schema(description = "메뉴 이름. 공백은 무시하고 같은 메뉴로 본다", example = "부대찌개")
        @NotBlank(message = "menu 를 입력해주세요.")
        @Size(max = 50, message = "menu 는 50자 이하로 입력해주세요.")
        String menu,

        @Schema(description = "이번 요청에만 쓸 알레르기 이름 (\"이 대화에서만\"). 보내지 않으면 내 알레르기(저장값)로 거른다. "
                + "빈 값(allergies=)을 보내면 알레르기 없이", example = "[\"우유\"]")
        @Size(max = 30, message = "allergies 는 30개 이하로 보내주세요.")
        List<@Size(max = 30, message = "알레르기 이름은 30자 이하로 입력해주세요.") String> allergies
) {
}
