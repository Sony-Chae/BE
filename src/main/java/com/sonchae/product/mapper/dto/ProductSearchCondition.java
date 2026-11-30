package com.sonchae.product.mapper.dto;

import com.sonchae.product.constants.ProductSort;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;

/**
 * Mapper 에 넘기는 검색 조건.
 * @param categoryId    소분류 id (subCategoryOnly=true) 또는 대분류 id (false → parent_id 로 검색)
 */
public record ProductSearchCondition(
        Long categoryId,
        boolean subCategoryOnly,
        String productGb,
        String keyword,
        ProductSort sort,
        int limit,
        long offset
) {
    public static ProductSearchCondition of(ProductSearchRequest request, boolean subCategoryOnly) {
        return new ProductSearchCondition(request.categoryId(), subCategoryOnly, request.productGb(),
                request.keyword(), request.sort(), request.size(), (long) request.page() * request.size());
    }
}
