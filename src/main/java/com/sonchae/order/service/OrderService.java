package com.sonchae.order.service;

import com.sonchae.cart.constants.CartItemStockStatus;
import com.sonchae.cart.mapper.CartItemMapper;
import com.sonchae.cart.mapper.dto.CartItemRow;
import com.sonchae.global.common.CursorResponse;
import com.sonchae.global.payload.code.error.OrderErrorCode;
import com.sonchae.global.payload.exception.GeneralException;
import com.sonchae.order.controller.dto.request.OrderCreateRequest;
import com.sonchae.order.controller.dto.request.OrderListRequest;
import com.sonchae.order.controller.dto.response.InsufficientItem;
import com.sonchae.order.controller.dto.response.OrderResponse;
import com.sonchae.order.controller.dto.response.OrderSummaryResponse;
import com.sonchae.order.domain.Order;
import com.sonchae.order.domain.OrderItem;
import com.sonchae.order.exception.OrderStockException;
import com.sonchae.order.mapper.OrderMapper;
import com.sonchae.order.mapper.dto.OrderCursor;
import com.sonchae.order.mapper.dto.OrderItemSummaryRow;
import com.sonchae.order.mapper.dto.OrderRow;
import com.sonchae.order.mapper.dto.OrderSummaryRow;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 주문서. <b>구매 유효성을 검증하고 금액을 확정하는 단계</b>다.
 *
 * <pre>
 * 장바구니   구매 의도를 관리한다          검증하지 않는다
 * 주문서     구매 유효성을 검증한다        "그 순간에는" 유효했다     ← 여기
 * 결제       실제 거래 정합성을 보장한다    원자적으로 성립했다
 * </pre>
 *
 * <p>재고를 예약하지 않는다. 생성 시 재고 검증은 <b>빠른 실패</b>를 위한 것이고 보장이 아니다 —
 * 조회한 값으로 판정하므로 결제 시점까지 유효함을 보장하지 못한다. 최종 판정은 결제 트랜잭션에서만 한다.
 *
 * <p>이 단계에서 일부러 넣지 않은 것: 조건부 UPDATE · 락 · 멱등키 · 만료 배치 · 쿠폰 할인 계산.
 * 실험으로 깨뜨려 보고 넣는다.
 */
@Service
@RequiredArgsConstructor
public class OrderService {

    /**
     * 배송비. 조건이 없어 상수로 둔다 — 무료배송 임계값 같은 조건이 생기면 그때 정책 클래스로 뽑는다
     * (호출부가 한 곳이라 뽑는 비용이 거의 없다).
     */
    private static final int SHIPPING_FEE = 3_000;

    private final OrderMapper orderMapper;

    /**
     * CartItemMapper 를 직접 쓴다. CartService 를 거치면 DTO 변환이 두 번 일어나고,
     * 소유권 보장은 쿼리의 WHERE user_id 에 있어 어느 쪽을 거쳐도 동일하다.
     * 도메인 경계를 엄격히 보면 CartService 를 거치는 것이 맞아 트레이드오프로 남긴다.
     */
    private final CartItemMapper cartItemMapper;

    @Transactional
    public OrderResponse create(Long userId, OrderCreateRequest request) {
        List<CartItemRow> rows = cartItemMapper.findByIdsAndUserId(request.cartItemIds(), userId);

        // 남의 항목·없는 항목·중복 id 가 섞이면 개수가 맞지 않는다. 부분 주문을 허용하지 않는다
        if (rows.size() != request.cartItemIds().size()) {
            throw new GeneralException(OrderErrorCode._ORDER_INVALID_ITEMS);
        }

        List<InsufficientItem> insufficient = rows.stream()
                .filter(row -> !CartItemStockStatus.of(row.stockQuantity(), row.quantity()).purchasable())
                .map(InsufficientItem::from)
                .toList();
        if (!insufficient.isEmpty()) {
            throw new OrderStockException(insufficient);
        }

        int itemsAmount = rows.stream().mapToInt(row -> row.unitPrice() * row.quantity()).sum();
        Order order = Order.create(userId, itemsAmount, SHIPPING_FEE);
        orderMapper.insert(order);

        List<OrderItem> items = rows.stream().map(OrderItem::from).toList();
        items.forEach(item -> item.assignOrderId(order.getId()));
        orderMapper.insertItems(items);

        // expires_at·payable 은 DB 가 계산하므로 저장된 행을 다시 읽어 응답한다
        return getOrder(userId, order.getId());
    }

    /**
     * 내 주문 목록 한 페이지. 쿼리 2개로 고정한다 —
     * 주문을 먼저 읽고, 그 id 목록으로 상품을 한 번에 읽어 자바에서 묶는다.
     * 행마다 서브쿼리를 두거나 주문마다 조회하면 페이지 크기만큼 쿼리가 늘어난다.
     */
    @Transactional(readOnly = true)
    public CursorResponse<OrderSummaryResponse> getMyOrders(Long userId, OrderListRequest request) {
        Long cursorId = request.cursor() == null ? null : OrderCursor.decode(request.cursor()).id();

        // hasNext 판정을 위해 한 건 더 읽는다
        List<OrderSummaryRow> rows = orderMapper.findSummariesByUserId(userId, cursorId, request.size() + 1);
        boolean hasNext = rows.size() > request.size();
        List<OrderSummaryRow> page = hasNext ? rows.subList(0, request.size()) : rows;

        if (page.isEmpty()) {
            return CursorResponse.of(List.of(), null);
        }

        Map<Long, List<OrderItemSummaryRow>> itemsByOrderId =
                orderMapper.findItemSummariesByOrderIds(page.stream().map(OrderSummaryRow::orderId).toList())
                        .stream()
                        .collect(Collectors.groupingBy(OrderItemSummaryRow::orderId));

        List<OrderSummaryResponse> content = page.stream()
                .map(order -> OrderSummaryResponse.of(
                        order, itemsByOrderId.getOrDefault(order.orderId(), List.of())))
                .toList();

        String nextCursor = hasNext ? OrderCursor.from(page.getLast()).encode() : null;
        return CursorResponse.of(content, nextCursor);
    }

    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long userId, Long orderId) {
        OrderRow order = orderMapper.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));
        return OrderResponse.of(order, orderMapper.findItemsByOrderId(orderId));
    }

    /**
     * 주문 취소. 지금은 PENDING 만 취소할 수 있다 — 결제된 주문의 취소(환불)는 결제 구현 후다.
     *
     * <p><b>조회 → 판정 → UPDATE 사이에 틈을 의도적으로 남겼다.</b> 동시에 두 번 취소하거나
     * 취소와 결제가 겹치면 둘 다 성공할 수 있다. 조건부 UPDATE 를 지금 넣으면
     * 실험 02(상태 전이 경쟁)에서 전후 비교 숫자를 얻을 수 없다.
     *
     * <p>만료된 주문서(PENDING 이지만 expires_at 지남)는 취소할 수 있게 둔다 —
     * 사용자 입장에서 목록에서 치우는 행위이고, 되돌릴 자원(예약 재고)이 없다.
     *
     * <p>쿠폰 반환(coupon_history_id -> NULL)은 쿠폰 할인 적용이 들어온 뒤에 넣는다.
     */
    @Transactional
    public OrderResponse cancel(Long userId, Long orderId) {
        OrderRow order = orderMapper.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new GeneralException(OrderErrorCode._ORDER_NOT_FOUND));

        if (!order.status().cancelable()) {
            throw new GeneralException(OrderErrorCode._ORDER_NOT_CANCELABLE);
        }

        orderMapper.updateCanceled(orderId);
        return getOrder(userId, orderId);
    }
}
