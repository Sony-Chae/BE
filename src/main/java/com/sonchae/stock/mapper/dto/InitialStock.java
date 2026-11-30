package com.sonchae.stock.mapper.dto;

/**
 * 상품 적재 시 넣는 초기 재고. product_id 는 적재 시점에 모르므로 report_no 로 찾는다.
 */
public record InitialStock(String reportNo, int quantity) {

    public static InitialStock of(String reportNo, int quantity) {
        return new InitialStock(reportNo, quantity);
    }
}
