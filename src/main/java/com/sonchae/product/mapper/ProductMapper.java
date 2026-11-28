package com.sonchae.product.mapper;

import com.sonchae.product.domain.Product;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper {

    /** report_no 기준 upsert. 이미 있으면 API 정보만 갱신하고 price/stock 은 유지한다. */
    int upsertAll(@Param("products") List<Product> products);

    List<String> findDistinctRawCategories();

    int updateCategoryIdByRawCategory(@Param("rawCategory") String rawCategory, @Param("categoryId") Long categoryId);

    long count();
}
