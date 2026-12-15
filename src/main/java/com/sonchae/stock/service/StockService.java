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
 * <p>조건부 UPDATE 로 검증과 차감을 한 문장에 수행한다 — 잔액과 같은 메커니즘이다.
 * 적용 행이 0 이면 재고가 부족하거나 상품이 없다.
 *
 * <p>chk_stock_quantity 는 음수만 막는다. 애플리케이션이 절대값을 계산해 덮어쓰면
 * CHECK 를 통과하면서 초과 판매가 난다. "판매 누적 ≤ 초기 재고" 는 DB 제약이 아니라
 * 차감 문장의 형태로만 성립한다.
 */
@Service
@RequiredArgsConstructor
public class StockService {

    private final StockMapper stockMapper;

    /**
     * 환불로 재고를 복구하고 이력을 남긴다. 증가는 CHECK 를 위반할 수 없어 조건부로 두지 않는다.
     * 이중 환불은 orders 조건부 전이가 막으므로 여기가 방어선이 아니다.
     */
    @Transactional
    public void restoreForOrder(Long productId, int quantity, Long orderId) {
        if (stockMapper.restoreQuantity(productId, quantity) == 0) {
            throw new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND);
        }

        int quantityAfter = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        stockMapper.insertHistory(StockHistory.orderCanceled(productId, quantity, quantityAfter, orderId));
    }

    /**
     * 관리자 입고로 재고를 늘리고 이력을 남긴다.
     *
     * @return 입고 후 재고. UPDATE 가 행을 잠근 뒤 읽으므로 다른 변경이 끼어들지 않은 값이다
     */
    @Transactional
    public int restock(Long productId, int quantity) {
        if (stockMapper.restoreQuantity(productId, quantity) == 0) {
            throw new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND);
        }

        int quantityAfter = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        stockMapper.insertHistory(StockHistory.restocked(productId, quantity, quantityAfter));
        return quantityAfter;
    }

    /** 주문 결제로 재고를 차감하고 이력을 남긴다. */
    @Transactional
    public void deductForOrder(Long productId, int quantity, Long orderId) {
        if (stockMapper.deductQuantity(productId, quantity) == 0) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        int quantityAfter = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(StockErrorCode._OUT_OF_STOCK));

        stockMapper.insertHistory(StockHistory.orderPaid(productId, quantity, quantityAfter, orderId));
    }

    /**
     * 외부 결제 시작으로 재고를 점유한다. <b>차감 자체는 결제와 같다</b> —
     * 조건부 UPDATE 로 "재고가 있으면 줄인다" 를 한 문장에 넣고 적용 행 수로 판정한다.
     *
     * <p>다른 점은 <b>확정 전이라 되돌릴 수 있다</b>는 것뿐이고, 그 사실을
     * {@code reason = ORDER_RESERVED} 로 기록한다.
     */
    @Transactional
    public void reserveForOrder(Long productId, int quantity, Long orderId) {
        if (stockMapper.deductQuantity(productId, quantity) == 0) {
            throw new GeneralException(StockErrorCode._OUT_OF_STOCK);
        }

        int quantityAfter = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(StockErrorCode._OUT_OF_STOCK));

        stockMapper.insertHistory(StockHistory.orderReserved(productId, quantity, quantityAfter, orderId));
    }

    /**
     * 점유를 해제한다. 승인 실패·사용자 이탈·주문서 만료에서 호출된다.
     *
     * <p>이력을 {@code ORDER_CANCELED} 와 구분한다 — 취소는 "팔린 것을 되돌린 것" 이고
     * 해제는 "팔리지 않은 것을 놓아준 것" 이다. 둘을 같은 사유로 적으면
     * 환불 건수와 이탈 건수가 섞인다.
     */
    @Transactional
    public void releaseForOrder(Long productId, int quantity, Long orderId) {
        if (stockMapper.restoreQuantity(productId, quantity) == 0) {
            throw new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND);
        }

        int quantityAfter = stockMapper.findQuantity(productId)
                .orElseThrow(() -> new GeneralException(ProductErrorCode._PRODUCT_NOT_FOUND));

        stockMapper.insertHistory(StockHistory.orderReleased(productId, quantity, quantityAfter, orderId));
    }
}
