package com.sonchae.allergen.controller.specification;

import com.sonchae.allergen.controller.dto.response.AllergensResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;

@Tag(name = "알레르기", description = "알레르기 목록·내 알레르기")
public interface AllergenSpecification {

    @Operation(summary = "알레르기 목록",
            description = """
                    알레르기 선택 화면에 쓸 목록입니다. 로그인하지 않아도 됩니다.

                    - `allergens`: 현행 표시 대상 19종 + 2028 시행 4종. `labelRequired=false` 면 상품 표시 의무가 없어 원재료로만 거릅니다
                    - `groups`: 한 번에 체크할 묶음 (예: 갑각류 → 게·새우). AI 장바구니 대화에서 묶음 이름을 말해도 같은 묶음으로 펼칩니다
                    """)
    @ApiResponse(responseCode = "200", description = "성공")
    ResponseEntity<AllergensResponse> getAllergens();
}
