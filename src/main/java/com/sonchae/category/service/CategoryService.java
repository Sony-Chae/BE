package com.sonchae.category.service;

import com.sonchae.category.controller.dto.response.CategoryResponse;
import com.sonchae.category.controller.dto.response.SubCategoryResponse;
import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.CategoryMapper;
import com.sonchae.category.mapper.dto.CategoryProductCount;
import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CategoryService {

    private final CategoryMapper categoryMapper;

    /** 대분류 → 소분류 트리. 대분류 상품 수는 하위 소분류 합계. */
    public List<CategoryResponse> getCategoryTree() {
        List<Category> categories = categoryMapper.findAll();
        Map<Long, Long> countByCategoryId = categoryMapper.countProductsByCategory().stream()
                .collect(Collectors.toMap(CategoryProductCount::getCategoryId, CategoryProductCount::getProductCount));
        Map<Long, List<Category>> childrenByParentId = categories.stream()
                .filter(c -> c.getParentId() != null)
                .collect(Collectors.groupingBy(Category::getParentId));

        return categories.stream()
                .filter(c -> c.getParentId() == null)
                .map(parent -> {
                    List<SubCategoryResponse> children = childrenByParentId.getOrDefault(parent.getId(), List.of()).stream()
                            .map(child -> new SubCategoryResponse(child.getId(), child.getName(),
                                    countByCategoryId.getOrDefault(child.getId(), 0L)))
                            .toList();
                    long total = children.stream().mapToLong(SubCategoryResponse::productCount).sum();
                    return new CategoryResponse(parent.getId(), parent.getName(), total, children);
                })
                .toList();
    }

    public Category getCategory(Long id) {
        return categoryMapper.findById(id)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._CATEGORY_NOT_FOUND));
    }
}
