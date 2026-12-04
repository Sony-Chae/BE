package com.sonchae.product.service;

import com.sonchae.category.service.CategoryService;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.global.util.LikeEscaper;
import com.sonchae.product.controller.dto.request.ProductCountRequest;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;
import com.sonchae.product.controller.dto.request.ProductSuggestionRequest;
import com.sonchae.product.controller.dto.response.ProductCountResponse;
import com.sonchae.product.controller.dto.response.ProductDetailResponse;
import com.sonchae.product.controller.dto.response.ProductSuggestionResponse;
import com.sonchae.product.controller.dto.response.ProductSummaryResponse;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.ProductCursor;
import com.sonchae.product.mapper.dto.ProductSearchCondition;
import com.sonchae.product.mapper.dto.ProductSummaryRow;
import com.sonchae.search.service.PopularSearchService;
import com.sonchae.search.service.RecentSearchService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {

    private final ProductMapper productMapper;
    private final CategoryService categoryService;
    private final RecentSearchService recentSearchService;
    private final PopularSearchService popularSearchService;

    private static final int SUGGESTION_LIMIT = 5;

    /**
     * 무한스크롤 목록. size + 1 건을 조회해서 1건 더 오면 다음 페이지가 있다고 본다 (COUNT 쿼리 없음).
     * 로그인 회원이 검색어로 첫 페이지를 조회했고 결과가 1건 이상이면 최근 검색어에 남기고 인기 검색어에도 센다
     * (스크롤로 이어 받는 요청은 같은 검색이라 제외).
     *
     * @param userId 비로그인이면 null
     */
    public CursorResponse<ProductSummaryResponse> search(Long userId, ProductSearchRequest request) {
        ProductCursor cursor = request.cursor() == null ? null : ProductCursor.decode(request.cursor(), request.sort());
        ProductSearchCondition condition =
                ProductSearchCondition.of(request, isSubCategory(request.categoryId()), cursor);

        List<ProductSummaryRow> rows = productMapper.search(condition);
        boolean hasNext = rows.size() > request.size();
        List<ProductSummaryRow> page = hasNext ? rows.subList(0, request.size()) : rows;

        String nextCursor = hasNext ? ProductCursor.from(page.getLast(), request.sort()).encode() : null;
        // 결과 0건 검색(오타·의미 없는 입력)은 최근·인기 검색어 모두에 남기지 않는다
        if (userId != null && request.keyword() != null && cursor == null && !page.isEmpty()) {
            recentSearchService.record(userId, request.keyword());
            popularSearchService.record(userId, request.keyword());
        }
        return CursorResponse.of(page.stream().map(ProductSummaryResponse::from).toList(), nextCursor);
    }

    /** 목록과 같은 필터의 총 개수. 필터가 바뀔 때만 호출하도록 목록 API 와 분리했다. */
    public ProductCountResponse count(ProductCountRequest request) {
        ProductSearchCondition condition = ProductSearchCondition.of(request, isSubCategory(request.categoryId()));
        return ProductCountResponse.from(productMapper.countBySearch(condition));
    }

    /** 검색어 자동완성 (입력 중 호출되므로 최근 검색어에는 남기지 않는다). */
    public List<ProductSuggestionResponse> suggest(ProductSuggestionRequest request) {
        return productMapper.findSuggestions(LikeEscaper.escape(request.keyword()), SUGGESTION_LIMIT).stream()
                .map(ProductSuggestionResponse::from)
                .toList();
    }

    public ProductDetailResponse getProduct(Long id) {
        return productMapper.findDetailById(id)
                .map(ProductDetailResponse::from)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));
    }

    /** 소분류(depth 2)면 category_id 로, 대분류면 parent_id 로 거른다. 없는 카테고리는 404. */
    private boolean isSubCategory(Long categoryId) {
        return categoryId != null && categoryService.getCategory(categoryId).getDepth() == 2;
    }
}
