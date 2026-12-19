package com.sonchae.allergen.mapper;

import com.sonchae.allergen.domain.Allergen;
import com.sonchae.allergen.domain.AllergenKeyword;
import com.sonchae.allergen.domain.ProductAllergen;
import com.sonchae.allergen.mapper.dto.ProductAllergenSourceRow;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AllergenMapper {

    List<Allergen> findAllAllergens();

    List<AllergenKeyword> findAllKeywords();

    /** id 오름차순 keyset 페이지. afterId 보다 큰 상품을 limit 개. */
    List<ProductAllergenSourceRow> findProductSources(@Param("afterId") long afterId, @Param("limit") int limit);

    int deleteAllProductAllergens();

    int insertProductAllergens(@Param("rows") List<ProductAllergen> rows);
}
