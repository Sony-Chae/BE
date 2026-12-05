package com.sonchae.order.mapper;

import com.sonchae.order.domain.Order;
import com.sonchae.order.domain.OrderItem;
import com.sonchae.order.mapper.dto.OrderItemRow;
import com.sonchae.order.mapper.dto.OrderRow;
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
}
