package com.sonchae.stock.service;

import com.sonchae.global.payload.code.error.ProductErrorCode;
import com.sonchae.global.payload.code.error.StockErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.stock.domain.StockHistory;
import com.sonchae.stock.mapper.StockMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 재고. 결제 트랜잭션 안에서 호출된다 (별도 트랜잭션을 열지 않는다).
 *
 * <p><b>조회 → 검증 → 절대값 UPDATE 구조를 의도적으로 남겼다.</b>
 * 동시 주문에서 두 요청이 같은 재고를 읽고 각자 계산한 값을 덮어쓰면
 * chk_stock_quantity 를 통과하면서 초과 판매가 난다 (Lost Update).
 * 실험 03 에서 재현한 뒤 조건부 UPDATE 와 비교한다.
 *
 * <p><b>차감 순서를 정렬하지 않는다.</b> 호출부가 주는 순서로 깎으므로
 * 주문 A(상품1→2)와 B(상품2→1)가 동시에 들어오면 데드락이 난다.
 * 그것도 재현 대상이고, 해결책(product_id 정렬)은 실험 후에 적용한다.
 */
@Service
@RequiredArgsConstructor
public class StockService {

    private final StockMapper stockMapper;

    /** 주문 결제로 재고를 차감하고 이력을 남긴다. */
    @Transactional
    public void deductForOrder(Long productId, int quantity, Long orderId) {
        int current = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        if (current < quantity) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        int quantityAfter = current - quantity;
        stockMapper.updateQuantity(productId, quantityAfter);
        stockMapper.insertHistory(StockHistory.orderPaid(productId, quantity, quantityAfter, orderId));
    }
}
