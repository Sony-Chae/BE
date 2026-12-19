package com.sonchae.aicart.domain;

import com.sonchae.aicart.constants.MenuFit;
import com.sonchae.aicart.constants.SubstituteKind;
import com.sonchae.aicart.mapper.dto.SubstituteProductRow;
import java.util.List;

/**
 * 재료를 대신할 수 있는 상품과 대신하는 칸. originalDish 는 메뉴 적합 확인이 적은 원래요리 (없으면 null). menuFit 은 맞음·애매만 온다 (아님은 판정에 안 간다).
 * containedIngredientIds 는 들어 있지만 칸을 덮지 않는 재료 ({@link Substitute}).
 */
public record SubstituteProduct(Long productId, String name, SubstituteKind kind, List<Long> coveredIngredientIds,
                                List<Long> containedIngredientIds, MenuFit menuFit, String originalDish) {

    public static SubstituteProduct of(SubstituteProductRow product, Substitute substitute, MenuFitJudgement menuFit) {
        return new SubstituteProduct(product.getId(), product.getName(), substitute.kind(), substitute.coveredIngredientIds(),
                substitute.containedIngredientIds(), menuFit.fit(), menuFit.originalDish());
    }
}
