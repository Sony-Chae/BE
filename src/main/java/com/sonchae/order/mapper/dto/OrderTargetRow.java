package com.sonchae.order.mapper.dto;

/**
 * 주문서 확정에 필요한 상품 정보. <b>주문이 자기 쿼리로 읽는다</b> —
 * 장바구니 표시용 DTO(CartItemRow)를 쓰면 화면용 변경이 영구 회계 기록의 의미를 바꾼다.
 *
 * @param originalPrice 정가 (product.price)
 * @param unitPrice     적용 단가. 상품 할인 중이면 할인가, 아니면 정가
 * @param stockQuantity 현재 재고. 주문서 생성 시 빠른 실패 판정에만 쓴다 (예약하지 않는다)
 */
public record OrderTargetRow(
        Long productId,
        String productName,
        int originalPrice,
        int unitPrice,
        int stockQuantity
) {
}
