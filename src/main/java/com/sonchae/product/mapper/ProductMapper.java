package com.sonchae.product.mapper;

import com.sonchae.product.domain.Product;
import com.sonchae.product.mapper.dto.BestSellerRow;
import com.sonchae.product.mapper.dto.IngredientCandidateRow;
import com.sonchae.product.mapper.dto.ProductDetailRow;
import com.sonchae.product.mapper.dto.ProductSearchCondition;
import com.sonchae.product.mapper.dto.ProductSuggestionRow;
import com.sonchae.product.mapper.dto.ProductSummaryRow;
import java.time.LocalDateTime;
import java.util.Collection;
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

    /**
     * AI 장바구니 재료 후보. 소분류 중 하나이고 상품명(공백 제거)에 검색어 중 하나가 들어간 상품 전부 (재고 0 포함, 정렬 없음).
     * keywords 는 공백을 지우고 LikeEscaper 로 이스케이프한 값이어야 한다. 비어 있으면 소분류 전체. categoryIds 는 비면 안 된다.
     */
    List<IngredientCandidateRow> findIngredientCandidates(@Param("categoryIds") List<Long> categoryIds,
                                                          @Param("keywords") List<String> escapedKeywords);

    /** 상품명에 검색어가 든 상품 중 제외 소분류에 들지 않는 것 (재료 후보를 넓혀 찾을 때) */
    List<IngredientCandidateRow> findIngredientCandidatesOutside(@Param("excludedCategoryIds") List<Long> excludedCategoryIds,
                                                                 @Param("keywords") List<String> keywords);

    /** 정해진 상품들을 후보 모양으로 (재고 0 포함, 정렬 없음). ids 는 비면 안 된다 */
    List<IngredientCandidateRow> findCandidatesByIds(@Param("ids") Collection<Long> ids);

    Optional<ProductDetailRow> findDetailById(@Param("id") Long id);

    /** report_no 기준 upsert. 이미 있으면 API 정보만 갱신하고 price 는 유지한다. (재고는 StockMapper) */
    int upsertAll(@Param("products") List<Product> products);

    List<String> findDistinctRawCategories();

    int updateCategoryIdByRawCategory(@Param("rawCategory") String rawCategory, @Param("categoryId") Long categoryId);

    long count();
}
