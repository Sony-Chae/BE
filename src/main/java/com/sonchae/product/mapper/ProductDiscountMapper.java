package com.sonchae.product.mapper;

import com.sonchae.product.domain.ProductDiscount;
import com.sonchae.product.mapper.dto.ProductPriceRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductDiscountMapper {

    /** 할인이 하나도 없거나, 현재 회차 시작일로부터 periodDays 일 이상 지났으면 true (날짜 기준). */
    boolean isRotationDue(@Param("periodDays") int periodDays);

    /** 재고가 있고 현재 회차에 없는 상품 중 무작위 limit 개. */
    List<ProductPriceRow> findRotationCandidates(@Param("limit") int limit);

    int deleteAll();

    int insertAll(@Param("discounts") List<ProductDiscount> discounts);
}
