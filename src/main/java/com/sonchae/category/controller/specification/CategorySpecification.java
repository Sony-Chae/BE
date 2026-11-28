package com.sonchae.category.controller.specification;

import com.sonchae.category.controller.dto.response.CategoryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.ResponseEntity;

@Tag(name = "카테고리", description = "상품 카테고리(대분류/소분류) 조회 API")
public interface CategorySpecification {

    @Operation(summary = "카테고리 트리 조회",
            description = "대분류 11개와 각 대분류의 소분류 목록을 sort_order 순으로 반환합니다.\n\n"
                    + "productCount 는 해당 카테고리에 속한 상품 수이며, 대분류는 하위 소분류 상품 수의 합입니다.\n\n"
                    + "id 규칙: 대분류 1~11, 소분류 = 대분류 id × 100 + 순번 (예: 101 = 과자·간식 > 과자·쿠키)")
    ResponseEntity<List<CategoryResponse>> getCategories();
}
