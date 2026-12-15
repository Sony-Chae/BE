package com.sonchae.product.mapper.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;

/** 판매 순위 1행: 목록 상품 정보 + 기간 내 판매 수량 */
@Getter
@NoArgsConstructor
public class BestSellerRow extends ProductSummaryRow {
    private Long soldCount;
}
