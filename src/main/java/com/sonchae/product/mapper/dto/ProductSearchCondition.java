package com.sonchae.product.mapper.dto;

import com.sonchae.global.util.LikeEscaper;
import com.sonchae.product.constants.ProductSort;
import com.sonchae.product.controller.dto.request.ProductCountRequest;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;

/**
 * Mapper 에 넘기는 검색 조건.
 * @param categoryId      소분류 id (subCategoryOnly=true) 또는 대분류 id (false → parent_id 로 검색)
 * @param keyword         LIKE 용으로 %, _ 를 이스케이프한 검색어 (원래 검색어는 request 쪽에 있다)
 * @param sort            목록 조회에서만 사용 (count 는 null)
 * @param cursor          첫 페이지거나 count 면 null
 * @param limit           다음 페이지 존재 여부를 알기 위해 size + 1. count 는 0 (미사용)
 */
public record ProductSearchCondition(
        Long categoryId,
        boolean subCategoryOnly,
        String productGb,
        String keyword,
        boolean includeSoldOut,
        boolean discountOnly,
        ProductSort sort,
        ProductCursor cursor,
        int limit
) {
    public static ProductSearchCondition of(ProductSearchRequest request, boolean subCategoryOnly, ProductCursor cursor) {
        return new ProductSearchCondition(request.categoryId(), subCategoryOnly, request.productGb(),
                LikeEscaper.escape(request.keyword()), request.includeSoldOut(), request.discountOnly(), request.sort(), cursor,
                request.size() + 1);
    }

    public static ProductSearchCondition of(ProductCountRequest request, boolean subCategoryOnly) {
        return new ProductSearchCondition(request.categoryId(), subCategoryOnly, request.productGb(),
                LikeEscaper.escape(request.keyword()), request.includeSoldOut(), request.discountOnly(), null, null, 0);
    }
}
