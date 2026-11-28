package com.sonchae.category.mapper;

import com.sonchae.category.domain.Category;
import com.sonchae.category.mapper.dto.CategoryProductCount;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface CategoryMapper {

    List<Category> findAll();

    Optional<Category> findById(@Param("id") Long id);

    /** 소분류별 상품 수 */
    List<CategoryProductCount> countProductsByCategory();
}
