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

    /**
     * 재고 차감. <b>의도적으로 조건부 UPDATE 가 아니다</b> — 서비스가 조회로 검증하고 절대값을 쓴다.
     * 동시 주문에서 초과 판매가 재현되게 둔다 (실험 03 의 "전" 상태).
     */
    int updateQuantity(@Param("productId") Long productId, @Param("quantity") int quantity);

    int insertHistory(StockHistory history);
}
