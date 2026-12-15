package com.sonchae.product.mapper;

import com.sonchae.product.domain.Product;
import com.sonchae.product.mapper.dto.BestSellerRow;
import com.sonchae.product.mapper.dto.ProductDetailRow;
import com.sonchae.product.mapper.dto.ProductSearchCondition;
import com.sonchae.product.mapper.dto.ProductSuggestionRow;
import com.sonchae.product.mapper.dto.ProductSummaryRow;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductMapper {

    List<ProductSummaryRow> search(ProductSearchCondition condition);

    long countBySearch(ProductSearchCondition condition);

    /** 자동완성. keyword 는 LikeEscaper 로 이스케이프한 값이어야 한다. */
    List<ProductSuggestionRow> findSuggestions(@Param("keyword") String escapedKeyword, @Param("limit") int limit);

    /** since 이후 결제 완료된 주문의 판매 수량 순 (취소 주문·품절 상품 제외) */
    List<BestSellerRow> findBestSellers(@Param("since") LocalDateTime since, @Param("limit") int limit);

    Optional<ProductDetailRow> findDetailById(@Param("id") Long id);

    /** report_no 기준 upsert. 이미 있으면 API 정보만 갱신하고 price 는 유지한다. (재고는 StockMapper) */
    int upsertAll(@Param("products") List<Product> products);

    List<String> findDistinctRawCategories();

    int updateCategoryIdByRawCategory(@Param("rawCategory") String rawCategory, @Param("categoryId") Long categoryId);

    long count();
}
