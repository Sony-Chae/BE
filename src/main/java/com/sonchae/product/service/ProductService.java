package com.sonchae.product.service;

import com.sonchae.category.domain.Category;
import com.sonchae.category.service.CategoryService;
import com.sonchae.global.common.PageResponse;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.product.controller.dto.response.ProductDetailResponse;
import com.sonchae.product.controller.dto.request.ProductSearchRequest;
import com.sonchae.product.controller.dto.response.ProductSummaryResponse;
import com.sonchae.product.mapper.ProductMapper;
import com.sonchae.product.mapper.dto.ProductSearchCondition;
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

    public PageResponse<ProductSummaryResponse> search(ProductSearchRequest request) {
        boolean subCategoryOnly = false;
        if (request.categoryId() != null) {
            Category category = categoryService.getCategory(request.categoryId()); // 없으면 404
            subCategoryOnly = category.getDepth() == 2;
        }
        ProductSearchCondition condition = new ProductSearchCondition(
                request.categoryId(), subCategoryOnly, request.productGb(), request.keyword(), request.sort(),
                request.size(), (long) request.page() * request.size());

        long total = productMapper.countBySearch(condition);
        List<ProductSummaryResponse> content = total == 0 ? List.of()
                : productMapper.search(condition).stream().map(ProductSummaryResponse::from).toList();
        return PageResponse.of(content, request.page(), request.size(), total);
    }

    public ProductDetailResponse getProduct(Long id) {
        return productMapper.findDetailById(id)
                .map(ProductDetailResponse::from)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));
    }
}
