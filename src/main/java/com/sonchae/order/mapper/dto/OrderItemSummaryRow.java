package com.sonchae.order.mapper.dto;

/** 목록 화면의 대표 상품·항목 수를 만들기 위한 최소 컬럼. orderId 로 묶는다. */
public record OrderItemSummaryRow(
        Long orderId,
        String productName,
        String imageUrl
) {
}
