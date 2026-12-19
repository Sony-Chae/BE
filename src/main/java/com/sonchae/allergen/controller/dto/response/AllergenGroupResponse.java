package com.sonchae.allergen.controller.dto.response;

import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenDictionary.Group;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "묶음 선택 (선택 화면에서 한 번에 체크)")
public record AllergenGroupResponse(
        @Schema(description = "묶음 이름", example = "갑각류") String name,
        @Schema(description = "묶음에 든 알레르기 id", example = "[8, 9]") List<Long> allergenIds
) {
    public static AllergenGroupResponse from(Group group) {
        return new AllergenGroupResponse(group.name(), group.allergens().stream().map(Allergen::getId).toList());
    }
}
