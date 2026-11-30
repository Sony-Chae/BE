package com.sonchae.product.mapper;

import com.sonchae.product.domain.Product;
import com.sonchae.product.mapper.dto.ProductDetailRow;
import com.sonchae.product.mapper.dto.ProductSearchCondition;
import com.sonchae.product.mapper.dto.ProductSummaryRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper {

    List<ProductSummaryRow> search(ProductSearchCondition condition);

    long countBySearch(ProductSearchCondition condition);

    Optional<ProductDetailRow> findDetailById(@Param("id") Long id);

    /** report_no 기준 upsert. 이미 있으면 API 정보만 갱신하고 price 는 유지한다. (재고는 StockMapper) */
    int upsertAll(@Param("products") List<Product> products);

    List<String> findDistinctRawCategories();

    int updateCategoryIdByRawCategory(@Param("rawCategory") String rawCategory, @Param("categoryId") Long categoryId);

    long count();
}
