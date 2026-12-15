package com.sonchae.stock.mapper;

import com.sonchae.stock.mapper.dto.InitialStock;
import com.sonchae.stock.domain.StockHistory;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface StockMapper {

    /** report_no 로 상품을 찾아 재고 행이 없을 때만 넣는다. 이미 있으면 현재 재고를 유지한다. */
    int insertInitialIfAbsent(@Param("stocks") List<InitialStock> stocks);

    Optional<Integer> findQuantity(@Param("productId") Long productId);

    /** 읽는 동안 재고가 바뀌지 않게 공유 잠금을 건다. 재입고 알림 신청이 입고와 엇갈리지 않게 한다 */
    Optional<Integer> findQuantityForShare(@Param("productId") Long productId);

    /**
     * 재고 차감. 검증과 차감을 한 문장으로 수행한다.
     *
     * @return 적용 행 수. 0 이면 재고가 부족하거나 상품이 없다
     */
    int deductQuantity(@Param("productId") Long productId, @Param("quantity") int quantity);

    /** 재고 복구. 증가는 chk_stock_quantity 를 위반할 수 없어 조건이 필요 없다. */
    int restoreQuantity(@Param("productId") Long productId, @Param("quantity") int quantity);

    int insertHistory(StockHistory history);
}
