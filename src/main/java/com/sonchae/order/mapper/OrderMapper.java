package com.sonchae.order.mapper;

import com.sonchae.order.domain.Order;
import com.sonchae.order.domain.OrderItem;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderItemSummaryRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.mapper.dto.OrderSummaryRow;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface OrderMapper {

    /** expires_at 은 DB 가 NOW() 기준으로 계산한다. 생성된 id 는 order.id 에 채워진다. */
    int insert(Order order);

    int insertItems(@Param("items") List<OrderItem> items);

    /** 남의 주문을 읽지 못하게 userId 를 조건에 함께 둔다. */
    Optional<OrderRow> findByIdAndUserId(@Param("orderId") Long orderId, @Param("userId") Long userId);

    List<OrderItemRow> findItemsByOrderId(@Param("orderId") Long orderId);

    /**
     * 내 주문 목록 한 페이지. 최신순(id DESC)이고 cursorId 가 있으면 그보다 작은 id 만 읽는다.
     * hasNext 판정을 위해 호출부가 size + 1 을 limit 으로 넘긴다.
     */
    List<OrderSummaryRow> findSummariesByUserId(@Param("userId") Long userId,
                                                @Param("cursorId") Long cursorId,
                                                @Param("limit") int limit);

    /** 목록의 대표 상품·항목 수를 만들기 위한 조회. 주문마다 쿼리를 돌리지 않게 id 목록으로 한 번에 읽는다. */
    List<OrderItemSummaryRow> findItemSummariesByOrderIds(@Param("orderIds") List<Long> orderIds);
}
